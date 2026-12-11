from typing import Optional
from uuid import UUID

from fastapi import APIRouter, Depends, Query, status

from app.api.dependencies import (
    get_current_user,
    get_project_repository,
    get_response_repository,
    require_roles,
)
from app.models.enums import ResponseStatus, UserRole
from app.models.user import User
from app.repositories.project_repository import ProjectRepository
from app.repositories.response_repository import ResponseRepository
from app.schemas.project import ProjectOut
from app.schemas.response import ProjectResponseCreateRequest, ProjectResponseOut, ResponsePage
from app.services import response_service

router = APIRouter(tags=["Responses"])


@router.get(
    "/responses/my",
    response_model=ResponsePage,
    summary="Получить свои отклики (для исполнителя)",
)
async def list_my_responses(
    page: int = Query(default=1, ge=1),
    page_size: int = Query(default=20, alias="pageSize", ge=1, le=100),
    status_filter: Optional[ResponseStatus] = Query(default=None, alias="status"),
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    response_repo: ResponseRepository = Depends(get_response_repository),
) -> ResponsePage:
    return await response_service.list_my_responses(
        response_repo,
        contractor=current_user,
        status_filter=status_filter,
        page=page,
        page_size=page_size,
    )


@router.get(
    "/projects/{project_id}/responses",
    response_model=ResponsePage,
    summary="Получить отклики на проект",
)
async def list_project_responses(
    project_id: UUID,
    page: int = Query(default=1, ge=1),
    page_size: int = Query(default=20, alias="pageSize", ge=1, le=100),
    status_filter: Optional[ResponseStatus] = Query(default=None, alias="status"),
    current_user: User = Depends(require_roles(UserRole.CUSTOMER)),
    response_repo: ResponseRepository = Depends(get_response_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> ResponsePage:
    return await response_service.list_project_responses(
        response_repo,
        project_repo,
        project_id=project_id,
        customer=current_user,
        status_filter=status_filter,
        page=page,
        page_size=page_size,
    )


@router.post(
    "/projects/{project_id}/responses",
    response_model=ProjectResponseOut,
    status_code=status.HTTP_201_CREATED,
    summary="Отправить отклик на проект",
)
async def create_project_response(
    project_id: UUID,
    payload: ProjectResponseCreateRequest,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    response_repo: ResponseRepository = Depends(get_response_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectResponseOut:
    return await response_service.create_project_response(
        response_repo,
        project_repo,
        project_id=project_id,
        contractor=current_user,
        payload=payload,
    )


@router.get(
    "/projects/{project_id}/responses/{response_id}",
    response_model=ProjectResponseOut,
    summary="Получить отдельный отклик",
)
async def get_project_response(
    project_id: UUID,
    response_id: UUID,
    current_user: User = Depends(get_current_user),
    response_repo: ResponseRepository = Depends(get_response_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectResponseOut:
    return await response_service.get_project_response(
        response_repo,
        project_repo,
        project_id=project_id,
        response_id=response_id,
        current_user=current_user,
    )


@router.post(
    "/projects/{project_id}/responses/{response_id}/select",
    response_model=ProjectOut,
    summary="Выбрать исполнителя по отклику",
)
async def select_project_contractor(
    project_id: UUID,
    response_id: UUID,
    current_user: User = Depends(require_roles(UserRole.CUSTOMER)),
    response_repo: ResponseRepository = Depends(get_response_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> ProjectOut:
    return await response_service.select_project_contractor(
        response_repo,
        project_repo,
        project_id=project_id,
        response_id=response_id,
        customer=current_user,
    )
