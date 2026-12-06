import math
from datetime import datetime, timezone
from typing import List, Optional
from uuid import UUID

from app.core.exceptions import ConflictError, ForbiddenError, NotFoundError
from app.models.enums import ProjectStatus, UserRole
from app.models.project import Project
from app.models.user import User
from app.repositories.project_repository import ProjectRepository
from app.schemas.common import MediaReference, Pagination
from app.schemas.project import ProjectCreateRequest, ProjectOut, ProjectPage, ProjectUpdateRequest
from app.schemas.user import UserPublic


def _utcnow_naive() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


def _dedupe_uuids(ids: List[UUID]) -> List[UUID]:
    return list(dict.fromkeys(ids))


async def _validate_photo_ids(
    repo: ProjectRepository,
    photo_ids: List[UUID],
) -> List[UUID]:
    unique_ids = _dedupe_uuids(photo_ids)
    if not unique_ids:
        return []
    media_map = await repo.get_media_map(unique_ids)
    if len(media_map) != len(unique_ids):
        raise NotFoundError("Одна или несколько фотографий не найдены")
    return unique_ids


def _to_user_public(user: User) -> UserPublic:
    return UserPublic(
        id=user.id,
        display_name=user.display_name,
        role=user.role,
    )


async def _serialize_projects(
    repo: ProjectRepository,
    projects: List[Project],
) -> List[ProjectOut]:
    if not projects:
        return []

    user_ids: List[UUID] = []
    media_ids: List[UUID] = []
    project_ids: List[UUID] = []

    for proj in projects:
        project_ids.append(proj.id)
        user_ids.append(proj.customer_id)
        if proj.contractor_id is not None:
            user_ids.append(proj.contractor_id)
        media_ids.extend(proj.photo_media_ids or [])

    users_map = await repo.get_users_map(_dedupe_uuids(user_ids))
    media_map = await repo.get_media_map(_dedupe_uuids(media_ids))
    response_counts = await repo.get_response_counts(project_ids)

    result: List[ProjectOut] = []
    for proj in projects:
        customer = users_map[proj.customer_id]
        contractor = users_map.get(proj.contractor_id) if proj.contractor_id else None
        photos = [
            MediaReference(media_id=media_map[mid].id, url=media_map[mid].url)
            for mid in (proj.photo_media_ids or [])
            if mid in media_map
        ]
        result.append(
            ProjectOut(
                id=proj.id,
                title=proj.title,
                description=proj.description,
                object_details=proj.object_details,
                customer=_to_user_public(customer),
                selected_contractor=(_to_user_public(contractor) if contractor else None),
                status=proj.status,
                photos=photos,
                response_count=response_counts.get(proj.id, 0),
                current_plan_id=getattr(proj, "current_plan_id", None),
                created_at=proj.created_at,
                updated_at=proj.updated_at,
                published_at=proj.published_at,
                completed_at=proj.completed_at,
            )
        )
    return result


def _ensure_can_view_project(project: Project, current_user: User) -> None:
    if current_user.role in (UserRole.ADMINISTRATOR, UserRole.MODERATOR):
        return
    if current_user.role == UserRole.CUSTOMER and project.customer_id == current_user.id:
        return
    if current_user.role == UserRole.CONTRACTOR and (
        project.contractor_id == current_user.id or project.status == ProjectStatus.PUBLISHED
    ):
        return
    raise ForbiddenError("Нет доступа к проекту")


async def create_project(
    repo: ProjectRepository,
    *,
    customer: User,
    payload: ProjectCreateRequest,
) -> ProjectOut:
    photo_ids = await _validate_photo_ids(repo, payload.photo_media_ids)
    now = _utcnow_naive()
    project = Project(
        customer_id=customer.id,
        title=payload.title.strip(),
        description=payload.description.strip(),
        object_details=payload.object_details.strip(),
        status=ProjectStatus.DRAFT,
        photo_media_ids=photo_ids,
        created_at=now,
        updated_at=now,
    )
    created = await repo.create(project)
    return (await _serialize_projects(repo, [created]))[0]


async def list_my_projects(
    repo: ProjectRepository,
    *,
    current_user: User,
    status_filter: Optional[ProjectStatus],
    page: int,
    page_size: int,
) -> ProjectPage:
    as_customer = current_user.role == UserRole.CUSTOMER
    projects, total = await repo.list_by_participant(
        user_id=current_user.id,
        as_customer=as_customer,
        status_filter=status_filter,
        page=page,
        page_size=page_size,
    )
    items = await _serialize_projects(repo, projects)
    total_pages = math.ceil(total / page_size) if total > 0 else 0
    return ProjectPage(
        items=items,
        pagination=Pagination(
            page=page,
            page_size=page_size,
            total=total,
            total_pages=total_pages,
        ),
    )


async def list_available_projects(
    repo: ProjectRepository,
    *,
    search: Optional[str],
    page: int,
    page_size: int,
) -> ProjectPage:
    projects, total = await repo.list_available(
        search=search,
        page=page,
        page_size=page_size,
    )
    items = await _serialize_projects(repo, projects)
    total_pages = math.ceil(total / page_size) if total > 0 else 0
    return ProjectPage(
        items=items,
        pagination=Pagination(
            page=page,
            page_size=page_size,
            total=total,
            total_pages=total_pages,
        ),
    )


async def get_project(
    repo: ProjectRepository,
    *,
    current_user: User,
    project_id: UUID,
) -> ProjectOut:
    project = await repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    _ensure_can_view_project(project, current_user)
    return (await _serialize_projects(repo, [project]))[0]


async def update_project(
    repo: ProjectRepository,
    *,
    current_user: User,
    project_id: UUID,
    payload: ProjectUpdateRequest,
) -> ProjectOut:
    project = await repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.customer_id != current_user.id:
        raise ForbiddenError("Редактировать проект может только заказчик — владелец проекта")
    if project.status != ProjectStatus.DRAFT:
        raise ConflictError("Редактирование доступно только для черновика проекта")

    if payload.title is not None:
        project.title = payload.title.strip()
    if payload.description is not None:
        project.description = payload.description.strip()
    if payload.object_details is not None:
        project.object_details = payload.object_details.strip()
    if payload.photo_media_ids is not None:
        project.photo_media_ids = await _validate_photo_ids(
            repo,
            payload.photo_media_ids,
        )

    project.updated_at = _utcnow_naive()
    updated = await repo.save(project)
    return (await _serialize_projects(repo, [updated]))[0]


async def publish_project(
    repo: ProjectRepository,
    *,
    current_user: User,
    project_id: UUID,
) -> ProjectOut:
    project = await repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.customer_id != current_user.id:
        raise ForbiddenError("Опубликовать проект может только его владелец")
    if project.status != ProjectStatus.DRAFT:
        raise ConflictError("Опубликовать можно только черновик проекта")

    now = _utcnow_naive()
    project.status = ProjectStatus.PUBLISHED
    project.published_at = now
    project.updated_at = now
    updated = await repo.save(project)
    return (await _serialize_projects(repo, [updated]))[0]
