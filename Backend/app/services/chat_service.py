import math
from datetime import datetime, timezone
from typing import Dict, List, Optional, Tuple
from uuid import UUID

from app.core.exceptions import ConflictError, ForbiddenError, NotFoundError
from app.models.chat import ChatMessage
from app.models.enums import ProjectStatus
from app.models.project import Project, ProjectResponse
from app.models.user import User
from app.repositories.chat_repository import ChatRepository
from app.schemas.chat import (
    ChatFolder,
    ChatListResponse,
    ChatMarkReadResponse,
    ChatMessageCreateRequest,
    ChatMessageOut,
    ChatMessagesResponse,
    ChatThreadSummaryOut,
    ChatUnreadByFolder,
)
from app.schemas.common import Pagination
from app.schemas.user import UserPublic


def _utcnow_naive() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


def _resolve_folder(project: Project, contractor_id: UUID) -> ChatFolder:
    if project.status in (ProjectStatus.COMPLETED, ProjectStatus.HIDDEN):
        return "archive"
    if project.contractor_id is not None:
        return "work" if project.contractor_id == contractor_id else "archive"
    return "offers"


def _serialize_message(msg: ChatMessage, current_user_id: UUID) -> ChatMessageOut:
    return ChatMessageOut(
        id=msg.id,
        project_id=msg.project_id,
        contractor_id=msg.contractor_id,
        sender_id=msg.sender_id,
        is_mine=msg.sender_id == current_user_id,
        body=msg.body,
        is_read=msg.is_read,
        created_at=msg.created_at,
    )


def _build_summary(
    *,
    project: Project,
    contractor_id: UUID,
    response: Optional[ProjectResponse],
    current_user_id: UUID,
    users_map: Dict[UUID, User],
    last_msg: Optional[ChatMessage],
    unread_count: int,
) -> ChatThreadSummaryOut:
    peer_id = contractor_id if current_user_id == project.customer_id else project.customer_id
    peer_user = users_map[peer_id]
    folder = _resolve_folder(project, contractor_id)
    last_activity = (
        last_msg.created_at
        if last_msg is not None
        else (response.created_at if response is not None else project.updated_at)
    )
    return ChatThreadSummaryOut(
        project_id=project.id,
        project_title=project.title,
        project_status=project.status,
        contractor_id=contractor_id,
        peer=UserPublic(
            id=peer_user.id,
            display_name=peer_user.display_name,
            role=peer_user.role,
        ),
        folder=folder,
        can_send_message=folder != "archive",
        unread_count=0 if folder == "archive" else unread_count,
        last_message=_serialize_message(last_msg, current_user_id) if last_msg else None,
        last_activity_at=last_activity,
    )


async def _ensure_thread_access(
    repo: ChatRepository,
    *,
    project_id: UUID,
    contractor_id: UUID,
    current_user: User,
) -> Tuple[Project, Optional[ProjectResponse]]:
    project = await repo.get_project_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")

    if current_user.id not in (project.customer_id, contractor_id):
        raise ForbiddenError("Нет доступа к этому чату")

    response = await repo.get_response(project_id, contractor_id)
    if response is None and project.contractor_id != contractor_id:
        raise NotFoundError("Диалог не найден")

    return project, response


async def list_chats(
    repo: ChatRepository,
    *,
    current_user: User,
    folder_filter: Optional[ChatFolder],
) -> ChatListResponse:
    refs = await repo.list_user_thread_refs(user_id=current_user.id)
    if not refs:
        return ChatListResponse(items=[], unread_by_folder=ChatUnreadByFolder())

    peer_ids = list(
        {cid if current_user.id == proj.customer_id else proj.customer_id for proj, cid, _ in refs}
    )
    users_map = await repo.get_users_map(peer_ids)
    pairs = [(proj.id, cid) for proj, cid, _ in refs]
    last_msgs, unread_map = await repo.get_thread_stats_for_user(
        pairs=pairs,
        current_user_id=current_user.id,
    )

    summaries: List[ChatThreadSummaryOut] = []
    unread_totals = {"offers": 0, "work": 0, "archive": 0}
    for proj, cid, resp in refs:
        summary = _build_summary(
            project=proj,
            contractor_id=cid,
            response=resp,
            current_user_id=current_user.id,
            users_map=users_map,
            last_msg=last_msgs.get((proj.id, cid)),
            unread_count=unread_map.get((proj.id, cid), 0),
        )
        unread_totals[summary.folder] += summary.unread_count
        if folder_filter is None or summary.folder == folder_filter:
            summaries.append(summary)

    summaries.sort(key=lambda s: (s.unread_count > 0, s.last_activity_at), reverse=True)
    return ChatListResponse(
        items=summaries,
        unread_by_folder=ChatUnreadByFolder(**unread_totals),
    )


async def list_thread_messages(
    repo: ChatRepository,
    *,
    project_id: UUID,
    contractor_id: UUID,
    current_user: User,
    page: int,
    page_size: int,
    mark_as_read: bool,
) -> ChatMessagesResponse:
    project, response = await _ensure_thread_access(
        repo,
        project_id=project_id,
        contractor_id=contractor_id,
        current_user=current_user,
    )
    if mark_as_read:
        await repo.mark_thread_as_read(
            project_id=project_id,
            contractor_id=contractor_id,
            reader_id=current_user.id,
        )

    items, total = await repo.list_messages(
        project_id=project_id,
        contractor_id=contractor_id,
        page=page,
        page_size=page_size,
    )
    peer_id = contractor_id if current_user.id == project.customer_id else project.customer_id
    users_map = await repo.get_users_map([peer_id])
    last_msgs, unread_map = await repo.get_thread_stats_for_user(
        pairs=[(project_id, contractor_id)],
        current_user_id=current_user.id,
    )
    summary = _build_summary(
        project=project,
        contractor_id=contractor_id,
        response=response,
        current_user_id=current_user.id,
        users_map=users_map,
        last_msg=last_msgs.get((project_id, contractor_id)),
        unread_count=unread_map.get((project_id, contractor_id), 0),
    )
    total_pages = math.ceil(total / page_size) if total > 0 else 0
    return ChatMessagesResponse(
        thread=summary,
        items=[_serialize_message(m, current_user.id) for m in items],
        pagination=Pagination(
            page=page,
            page_size=page_size,
            total=total,
            total_pages=total_pages,
        ),
    )


async def send_message(
    repo: ChatRepository,
    *,
    project_id: UUID,
    contractor_id: UUID,
    current_user: User,
    payload: ChatMessageCreateRequest,
) -> ChatMessageOut:
    project, _ = await _ensure_thread_access(
        repo,
        project_id=project_id,
        contractor_id=contractor_id,
        current_user=current_user,
    )
    if _resolve_folder(project, contractor_id) == "archive":
        raise ConflictError("Переписка закрыта и находится в архиве")

    message = ChatMessage(
        project_id=project_id,
        contractor_id=contractor_id,
        sender_id=current_user.id,
        body=payload.body,
        is_read=False,
        created_at=_utcnow_naive(),
    )
    created = await repo.create_message(message)
    return _serialize_message(created, current_user.id)


async def mark_thread_read(
    repo: ChatRepository,
    *,
    project_id: UUID,
    contractor_id: UUID,
    current_user: User,
) -> ChatMarkReadResponse:
    await _ensure_thread_access(
        repo,
        project_id=project_id,
        contractor_id=contractor_id,
        current_user=current_user,
    )
    count = await repo.mark_thread_as_read(
        project_id=project_id,
        contractor_id=contractor_id,
        reader_id=current_user.id,
    )
    return ChatMarkReadResponse(marked_count=count)
