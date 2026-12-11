from uuid import UUID

from fastapi import APIRouter, Depends, status

from app.api.dependencies import (
    get_current_user,
    get_plan_repository,
    get_project_repository,
    require_roles,
)
from app.models.enums import UserRole
from app.models.user import User
from app.repositories.plan_repository import PlanRepository
from app.repositories.project_repository import ProjectRepository
from app.schemas.plan import (
    PlanDecisionRequest,
    WorkPlanListResponse,
    WorkPlanOut,
    WorkPlanUpsertRequest,
)
from app.services import plan_service

router = APIRouter(prefix="/projects/{project_id}/plans", tags=["Plans"])


@router.get(
    "",
    response_model=WorkPlanListResponse,
    summary="Получить список версий плана проекта",
)
async def list_project_plans(
    project_id: UUID,
    current_user: User = Depends(get_current_user),
    plan_repo: PlanRepository = Depends(get_plan_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> WorkPlanListResponse:
    return await plan_service.list_project_plans(
        plan_repo,
        project_repo,
        project_id=project_id,
        current_user=current_user,
    )


@router.post(
    "",
    response_model=WorkPlanOut,
    status_code=status.HTTP_201_CREATED,
    summary="Создать план работ",
)
async def create_project_plan(
    project_id: UUID,
    payload: WorkPlanUpsertRequest,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    plan_repo: PlanRepository = Depends(get_plan_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> WorkPlanOut:
    return await plan_service.create_project_plan(
        plan_repo,
        project_repo,
        project_id=project_id,
        contractor=current_user,
        payload=payload,
    )


@router.get(
    "/{plan_id}",
    response_model=WorkPlanOut,
    summary="Получить версию плана",
)
async def get_project_plan(
    project_id: UUID,
    plan_id: UUID,
    current_user: User = Depends(get_current_user),
    plan_repo: PlanRepository = Depends(get_plan_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> WorkPlanOut:
    return await plan_service.get_project_plan(
        plan_repo,
        project_repo,
        project_id=project_id,
        plan_id=plan_id,
        current_user=current_user,
    )


@router.put(
    "/{plan_id}",
    response_model=WorkPlanOut,
    summary="Изменить черновик плана",
)
async def update_project_plan(
    project_id: UUID,
    plan_id: UUID,
    payload: WorkPlanUpsertRequest,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    plan_repo: PlanRepository = Depends(get_plan_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> WorkPlanOut:
    return await plan_service.update_project_plan(
        plan_repo,
        project_repo,
        project_id=project_id,
        plan_id=plan_id,
        contractor=current_user,
        payload=payload,
    )


@router.post(
    "/{plan_id}/submit",
    response_model=WorkPlanOut,
    summary="Отправить план на согласование",
)
async def submit_project_plan(
    project_id: UUID,
    plan_id: UUID,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    plan_repo: PlanRepository = Depends(get_plan_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> WorkPlanOut:
    return await plan_service.submit_project_plan(
        plan_repo,
        project_repo,
        project_id=project_id,
        plan_id=plan_id,
        contractor=current_user,
    )


@router.post(
    "/{plan_id}/decision",
    response_model=WorkPlanOut,
    summary="Согласовать план или вернуть на доработку",
)
async def decide_project_plan(
    project_id: UUID,
    plan_id: UUID,
    payload: PlanDecisionRequest,
    current_user: User = Depends(require_roles(UserRole.CUSTOMER)),
    plan_repo: PlanRepository = Depends(get_plan_repository),
    project_repo: ProjectRepository = Depends(get_project_repository),
) -> WorkPlanOut:
    return await plan_service.decide_project_plan(
        plan_repo,
        project_repo,
        project_id=project_id,
        plan_id=plan_id,
        customer=current_user,
        payload=payload,
    )
