import math
from datetime import datetime, timezone
from typing import List, Optional
from uuid import UUID

from app.core.exceptions import ConflictError, ForbiddenError, NotFoundError
from app.models.enums import ProjectStatus, ResponseStatus, UserRole
from app.models.project import ProjectResponse
from app.models.user import User
from app.repositories.project_repository import ProjectRepository
from app.repositories.response_repository import ResponseRepository
from app.schemas.common import Pagination
from app.schemas.project import ProjectOut
from app.schemas.response import ProjectResponseCreateRequest, ProjectResponseOut, ResponsePage
from app.schemas.user import UserPublic
from app.services import project_service


def _utcnow_naive() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


async def _serialize_responses(
    repo: ResponseRepository,
    responses: List[ProjectResponse],
) -> List[ProjectResponseOut]:
    if not responses:
        return []

    contractor_ids = list(dict.fromkeys(r.contractor_id for r in responses))
    users_map = await repo.get_users_map(contractor_ids)
    stats_map = await repo.get_review_stats(contractor_ids)

    result: List[ProjectResponseOut] = []
    for resp in responses:
        contractor = users_map[resp.contractor_id]
        review_count, avg_rating = stats_map.get(contractor.id, (0, None))
        result.append(
            ProjectResponseOut(
                id=resp.id,
                project_id=resp.project_id,
                contractor=UserPublic(
                    id=contractor.id,
                    display_name=contractor.display_name,
                    role=contractor.role,
                    review_count=review_count,
                    average_rating=avg_rating,
                ),
                message=resp.message,
                status=resp.status,
                created_at=resp.created_at,
            )
        )
    return result


async def create_project_response(
    response_repo: ResponseRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    contractor: User,
    payload: ProjectResponseCreateRequest,
) -> ProjectResponseOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.status != ProjectStatus.PUBLISHED:
        raise ConflictError("Откликнуться можно только на опубликованный проект")

    existing = await response_repo.get_by_project_and_contractor(
        project_id,
        contractor.id,
    )
    if existing is not None:
        raise ConflictError("Вы уже отправили отклик на этот проект")

    response = ProjectResponse(
        project_id=project_id,
        contractor_id=contractor.id,
        message=payload.message.strip(),
        status=ResponseStatus.PENDING,
        created_at=_utcnow_naive(),
    )
    created = await response_repo.create(response)
    return (await _serialize_responses(response_repo, [created]))[0]


async def list_project_responses(
    response_repo: ResponseRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    customer: User,
    status_filter: Optional[ResponseStatus],
    page: int,
    page_size: int,
) -> ResponsePage:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.customer_id != customer.id:
        raise ForbiddenError("Просматривать отклики может только владелец проекта")

    items, total = await response_repo.list_for_project(
        project_id=project_id,
        status_filter=status_filter,
        page=page,
        page_size=page_size,
    )
    serialized = await _serialize_responses(response_repo, items)
    total_pages = math.ceil(total / page_size) if total > 0 else 0
    return ResponsePage(
        items=serialized,
        pagination=Pagination(
            page=page,
            page_size=page_size,
            total=total,
            total_pages=total_pages,
        ),
    )


async def list_my_responses(
    response_repo: ResponseRepository,
    *,
    contractor: User,
    status_filter: Optional[ResponseStatus],
    page: int,
    page_size: int,
) -> ResponsePage:
    items, total = await response_repo.list_for_contractor(
        contractor_id=contractor.id,
        status_filter=status_filter,
        page=page,
        page_size=page_size,
    )
    serialized = await _serialize_responses(response_repo, items)
    total_pages = math.ceil(total / page_size) if total > 0 else 0
    return ResponsePage(
        items=serialized,
        pagination=Pagination(
            page=page,
            page_size=page_size,
            total=total,
            total_pages=total_pages,
        ),
    )


async def get_project_response(
    response_repo: ResponseRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    response_id: UUID,
    current_user: User,
) -> ProjectResponseOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")

    resp = await response_repo.get_by_id(response_id)
    if resp is None or resp.project_id != project.id:
        raise NotFoundError("Отклик не найден")

    is_owner = project.customer_id == current_user.id
    is_author = resp.contractor_id == current_user.id
    is_staff = current_user.role in (UserRole.ADMINISTRATOR, UserRole.MODERATOR)
    if not (is_owner or is_author or is_staff):
        raise ForbiddenError("Нет доступа к отклику")

    return (await _serialize_responses(response_repo, [resp]))[0]


async def select_project_contractor(
    response_repo: ResponseRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    response_id: UUID,
    customer: User,
) -> ProjectOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.customer_id != customer.id:
        raise ForbiddenError("Выбирать исполнителя может только владелец проекта")
    if project.status != ProjectStatus.PUBLISHED:
        raise ConflictError("Выбор исполнителя недоступен в текущем статусе проекта")

    resp = await response_repo.get_by_id(response_id)
    if resp is None or resp.project_id != project.id:
        raise NotFoundError("Отклик не найден")
    if resp.status != ResponseStatus.PENDING:
        raise ConflictError("Этот отклик уже обработан")

    updated_project = await response_repo.select_contractor(
        project=project,
        selected_response=resp,
        updated_at=_utcnow_naive(),
    )
    return (await project_service._serialize_projects(project_repo, [updated_project]))[0]
