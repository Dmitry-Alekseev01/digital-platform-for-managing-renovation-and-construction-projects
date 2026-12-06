from typing import Optional
from uuid import UUID

from fastapi import APIRouter, Depends, Query, status

from app.api.dependencies import get_current_user, get_project_repository, require_roles
from app.core.exceptions import AppException
from app.models.enums import ProjectStatus, UserRole
from app.models.user import User
from app.repositories.project_repository import ProjectRepository
from app.schemas.project import ProjectCreateRequest, ProjectOut, ProjectPage, ProjectUpdateRequest
from app.services import project_service

router = APIRouter(prefix="/projects", tags=["Projects"])


@router.get(
    "",
    response_model=ProjectPage,
    summary="Получить проекты текущего пользователя",
)
async def list_my_projects(
    page: int = Query(default=1, ge=1),
    page_size: int = Query(default=20, alias="pageSize", ge=1, le=100),
    status_filter: Optional[ProjectStatus] = Query(default=None, alias="status"),
    current_user: User = Depends(
        require_roles(UserRole.CUSTOMER, UserRole.CONTRACTOR),
    ),
    repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectPage:
    return await project_service.list_my_projects(
        repo,
        current_user=current_user,
        status_filter=status_filter,
        page=page,
        page_size=page_size,
    )


@router.post(
    "",
    response_model=ProjectOut,
    status_code=status.HTTP_201_CREATED,
    summary="Создать запрос на работы",
)
async def create_project(
    payload: ProjectCreateRequest,
    current_user: User = Depends(require_roles(UserRole.CUSTOMER)),
    repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectOut:
    return await project_service.create_project(
        repo,
        customer=current_user,
        payload=payload,
    )


@router.get(
    "/available",
    response_model=ProjectPage,
    summary="Получить опубликованные запросы, доступные для отклика",
)
async def list_available_projects(
    page: int = Query(default=1, ge=1),
    page_size: int = Query(default=20, alias="pageSize", ge=1, le=100),
    search: Optional[str] = Query(default=None, max_length=200),
    _: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectPage:
    return await project_service.list_available_projects(
        repo,
        search=search,
        page=page,
        page_size=page_size,
    )


@router.get(
    "/{project_id}",
    response_model=ProjectOut,
    summary="Получить карточку проекта",
)
async def get_project(
    project_id: UUID,
    current_user: User = Depends(get_current_user),
    repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectOut:
    return await project_service.get_project(
        repo,
        current_user=current_user,
        project_id=project_id,
    )


@router.patch(
    "/{project_id}",
    response_model=ProjectOut,
    summary="Изменить черновик запроса на работы",
)
async def update_project(
    project_id: UUID,
    payload: ProjectUpdateRequest,
    current_user: User = Depends(require_roles(UserRole.CUSTOMER)),
    repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectOut:
    if not payload.model_fields_set:
        raise AppException(
            status_code=422,
            code="validation_error",
            message="Не переданы поля для обновления",
        )
    return await project_service.update_project(
        repo,
        current_user=current_user,
        project_id=project_id,
        payload=payload,
    )


@router.post(
    "/{project_id}/publish",
    response_model=ProjectOut,
    summary="Опубликовать запрос на работы",
)
async def publish_project(
    project_id: UUID,
    current_user: User = Depends(require_roles(UserRole.CUSTOMER)),
    repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectOut:
    return await project_service.publish_project(
        repo,
        current_user=current_user,
        project_id=project_id,
    )
