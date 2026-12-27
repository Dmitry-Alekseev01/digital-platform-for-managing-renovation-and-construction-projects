from typing import Optional
from uuid import UUID

from fastapi import APIRouter, Depends, Query, status

from app.api.dependencies import get_chat_repository, get_current_user
from app.models.user import User
from app.repositories.chat_repository import ChatRepository
from app.schemas.chat import (
    ChatFolder,
    ChatListResponse,
    ChatMarkReadResponse,
    ChatMessageCreateRequest,
    ChatMessageOut,
    ChatMessagesResponse,
)
from app.services import chat_service

router = APIRouter(prefix="/chats", tags=["Chats"])


@router.get(
    "",
    response_model=ChatListResponse,
    summary="Получить список диалогов по заявкам и проектам",
)
async def list_chats(
    folder: Optional[ChatFolder] = Query(default=None),
    current_user: User = Depends(get_current_user),
    repo: ChatRepository = Depends(get_chat_repository),
) -> ChatListResponse:
    return await chat_service.list_chats(
        repo,
        current_user=current_user,
        folder_filter=folder,
    )


@router.get(
    "/{project_id}/{contractor_id}/messages",
    response_model=ChatMessagesResponse,
    summary="Получить историю переписки по проекту с мастером",
)
async def list_thread_messages(
    project_id: UUID,
    contractor_id: UUID,
    page: int = Query(default=1, ge=1),
    page_size: int = Query(default=50, alias="pageSize", ge=1, le=100),
    mark_as_read: bool = Query(default=True, alias="markAsRead"),
    current_user: User = Depends(get_current_user),
    repo: ChatRepository = Depends(get_chat_repository),
) -> ChatMessagesResponse:
    return await chat_service.list_thread_messages(
        repo,
        project_id=project_id,
        contractor_id=contractor_id,
        current_user=current_user,
        page=page,
        page_size=page_size,
        mark_as_read=mark_as_read,
    )


@router.post(
    "/{project_id}/{contractor_id}/messages",
    response_model=ChatMessageOut,
    status_code=status.HTTP_201_CREATED,
    summary="Отправить сообщение в чат по проекту",
)
async def send_message(
    project_id: UUID,
    contractor_id: UUID,
    payload: ChatMessageCreateRequest,
    current_user: User = Depends(get_current_user),
    repo: ChatRepository = Depends(get_chat_repository),
) -> ChatMessageOut:
    return await chat_service.send_message(
        repo,
        project_id=project_id,
        contractor_id=contractor_id,
        current_user=current_user,
        payload=payload,
    )


@router.post(
    "/{project_id}/{contractor_id}/read",
    response_model=ChatMarkReadResponse,
    summary="Отметить входящие сообщения в диалоге прочитанными",
)
async def mark_thread_read(
    project_id: UUID,
    contractor_id: UUID,
    current_user: User = Depends(get_current_user),
    repo: ChatRepository = Depends(get_chat_repository),
) -> ChatMarkReadResponse:
    return await chat_service.mark_thread_read(
        repo,
        project_id=project_id,
        contractor_id=contractor_id,
        current_user=current_user,
    )
