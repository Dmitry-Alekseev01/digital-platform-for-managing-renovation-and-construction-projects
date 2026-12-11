from datetime import datetime, timezone
from typing import Dict, List
from uuid import UUID

from app.core.exceptions import ConflictError, ForbiddenError, NotFoundError
from app.models.enums import PlanStatus, ProjectStatus, StageStatus, UserRole
from app.models.plan import WorkPlan, WorkStage
from app.models.project import Project
from app.models.user import User
from app.repositories.plan_repository import PlanRepository
from app.repositories.project_repository import ProjectRepository
from app.schemas.common import Money
from app.schemas.plan import (
    PlanDecisionRequest,
    WorkPlanListResponse,
    WorkPlanOut,
    WorkPlanUpsertRequest,
    WorkStageInput,
    WorkStageOut,
)


def _utcnow_naive() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


def _ensure_project_participant(project: Project, current_user: User) -> None:
    if current_user.role in (UserRole.ADMINISTRATOR, UserRole.MODERATOR):
        return
    if project.customer_id == current_user.id or project.contractor_id == current_user.id:
        return
    raise ForbiddenError("Нет доступа к планам этого проекта")


def _build_stage_models(stages_input: List[WorkStageInput]) -> List[WorkStage]:
    return [
        WorkStage(
            title=item.title.strip(),
            description=item.description.strip(),
            planned_start_date=item.planned_start_date,
            planned_end_date=item.planned_end_date,
            estimated_cost_amount=item.estimated_cost.amount,
            estimated_cost_currency=item.estimated_cost.currency,
            status=StageStatus.NOT_STARTED,
        )
        for item in stages_input
    ]


def _serialize_plan(plan: WorkPlan, report_counts: Dict[UUID, int]) -> WorkPlanOut:
    stages_out = [
        WorkStageOut(
            id=st.id,
            title=st.title,
            description=st.description,
            planned_start_date=st.planned_start_date,
            planned_end_date=st.planned_end_date,
            estimated_cost=Money(
                amount=st.estimated_cost_amount,
                currency=st.estimated_cost_currency,
            ),
            status=st.status,
            actual_cost=(
                Money(amount=st.actual_cost_amount, currency=st.actual_cost_currency)
                if st.actual_cost_amount is not None and st.actual_cost_currency
                else None
            ),
            reports_count=report_counts.get(st.id, 0),
        )
        for st in (plan.stages or [])
    ]
    return WorkPlanOut(
        id=plan.id,
        project_id=plan.project_id,
        version=plan.version,
        works_description=plan.works_description,
        planned_start_date=plan.planned_start_date,
        planned_end_date=plan.planned_end_date,
        estimated_cost=Money(
            amount=plan.estimated_cost_amount,
            currency=plan.estimated_cost_currency,
        ),
        status=plan.status,
        stages=stages_out,
        submitted_at=plan.submitted_at,
        decided_at=plan.decided_at,
        decision_comment=plan.decision_comment,
        created_at=plan.created_at,
    )


async def _serialize_plans(
    plan_repo: PlanRepository,
    plans: List[WorkPlan],
) -> List[WorkPlanOut]:
    stage_ids = [st.id for plan in plans for st in (plan.stages or [])]
    report_counts = await plan_repo.get_stage_report_counts(stage_ids)
    return [_serialize_plan(plan, report_counts) for plan in plans]


async def list_project_plans(
    plan_repo: PlanRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    current_user: User,
) -> WorkPlanListResponse:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    _ensure_project_participant(project, current_user)

    plans = await plan_repo.list_by_project(project_id)
    items = await _serialize_plans(plan_repo, plans)
    return WorkPlanListResponse(items=items)


async def get_project_plan(
    plan_repo: PlanRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    plan_id: UUID,
    current_user: User,
) -> WorkPlanOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    _ensure_project_participant(project, current_user)

    plan = await plan_repo.get_by_id(plan_id)
    if plan is None or plan.project_id != project.id:
        raise NotFoundError("План работ не найден")
    return (await _serialize_plans(plan_repo, [plan]))[0]


async def create_project_plan(
    plan_repo: PlanRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    contractor: User,
    payload: WorkPlanUpsertRequest,
) -> WorkPlanOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.contractor_id != contractor.id:
        raise ForbiddenError("Составлять план может только выбранный исполнитель проекта")
    if project.status != ProjectStatus.CONTRACTOR_SELECTED:
        raise ConflictError("Создание плана недоступно в текущем статусе проекта")

    existing_plans = await plan_repo.list_by_project(project_id)
    if any(p.status == PlanStatus.DRAFT for p in existing_plans):
        raise ConflictError("У проекта уже есть черновик плана — отредактируйте его")
    if any(p.status in (PlanStatus.SUBMITTED, PlanStatus.APPROVED) for p in existing_plans):
        raise ConflictError("План уже отправлен или согласован")

    next_version = (await plan_repo.get_max_version(project_id)) + 1
    plan = WorkPlan(
        project_id=project_id,
        version=next_version,
        works_description=payload.works_description.strip(),
        planned_start_date=payload.planned_start_date,
        planned_end_date=payload.planned_end_date,
        estimated_cost_amount=payload.estimated_cost.amount,
        estimated_cost_currency=payload.estimated_cost.currency,
        status=PlanStatus.DRAFT,
        created_at=_utcnow_naive(),
    )
    stages = _build_stage_models(payload.stages)
    created = await plan_repo.create_plan(
        plan=plan,
        stages=stages,
        supersede_revision_requested=True,
    )
    return (await _serialize_plans(plan_repo, [created]))[0]


async def update_project_plan(
    plan_repo: PlanRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    plan_id: UUID,
    contractor: User,
    payload: WorkPlanUpsertRequest,
) -> WorkPlanOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.contractor_id != contractor.id:
        raise ForbiddenError("Редактировать план может только выбранный исполнитель")

    plan = await plan_repo.get_by_id(plan_id)
    if plan is None or plan.project_id != project.id:
        raise NotFoundError("План работ не найден")
    if plan.status != PlanStatus.DRAFT:
        raise ConflictError("Редактировать можно только черновик плана")

    plan.works_description = payload.works_description.strip()
    plan.planned_start_date = payload.planned_start_date
    plan.planned_end_date = payload.planned_end_date
    plan.estimated_cost_amount = payload.estimated_cost.amount
    plan.estimated_cost_currency = payload.estimated_cost.currency

    new_stages = _build_stage_models(payload.stages)
    updated = await plan_repo.replace_draft_plan(plan=plan, new_stages=new_stages)
    return (await _serialize_plans(plan_repo, [updated]))[0]


async def submit_project_plan(
    plan_repo: PlanRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    plan_id: UUID,
    contractor: User,
) -> WorkPlanOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.contractor_id != contractor.id:
        raise ForbiddenError("Отправить план может только выбранный исполнитель")
    if project.status != ProjectStatus.CONTRACTOR_SELECTED:
        raise ConflictError("Отправка плана недоступна в текущем статусе проекта")

    plan = await plan_repo.get_by_id(plan_id)
    if plan is None or plan.project_id != project.id:
        raise NotFoundError("План работ не найден")
    if plan.status != PlanStatus.DRAFT:
        raise ConflictError("Отправить на согласование можно только черновик плана")

    submitted = await plan_repo.submit_plan(
        plan=plan,
        project=project,
        now=_utcnow_naive(),
    )
    return (await _serialize_plans(plan_repo, [submitted]))[0]


async def decide_project_plan(
    plan_repo: PlanRepository,
    project_repo: ProjectRepository,
    *,
    project_id: UUID,
    plan_id: UUID,
    customer: User,
    payload: PlanDecisionRequest,
) -> WorkPlanOut:
    project = await project_repo.get_by_id(project_id)
    if project is None:
        raise NotFoundError("Проект не найден")
    if project.customer_id != customer.id:
        raise ForbiddenError("Согласовывать план может только заказчик проекта")
    if project.status != ProjectStatus.PLAN_APPROVAL:
        raise ConflictError("Проект не ожидает согласования плана")

    plan = await plan_repo.get_by_id(plan_id)
    if plan is None or plan.project_id != project.id:
        raise NotFoundError("План работ не найден")
    if plan.status != PlanStatus.SUBMITTED:
        raise ConflictError("План не находится на согласовании")

    if payload.decision == "approve":
        new_plan_status = PlanStatus.APPROVED
        new_project_status = ProjectStatus.IN_PROGRESS
    else:
        new_plan_status = PlanStatus.REVISION_REQUESTED
        new_project_status = ProjectStatus.CONTRACTOR_SELECTED

    comment = payload.comment.strip() if payload.comment else None
    decided = await plan_repo.decide_plan(
        plan=plan,
        project=project,
        new_plan_status=new_plan_status,
        new_project_status=new_project_status,
        comment=comment,
        now=_utcnow_naive(),
    )
    return (await _serialize_plans(plan_repo, [decided]))[0]
