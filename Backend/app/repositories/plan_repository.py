from datetime import datetime
from typing import Dict, List, Optional
from uuid import UUID

from sqlalchemy import delete, func, select, update
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.models.enums import PlanStatus, ProjectStatus
from app.models.plan import WorkPlan, WorkReport, WorkStage
from app.models.project import Project


class PlanRepository:
    def __init__(self, db: AsyncSession) -> None:
        self.db = db

    async def list_by_project(self, project_id: UUID) -> List[WorkPlan]:
        stmt = (
            select(WorkPlan)
            .options(selectinload(WorkPlan.stages))
            .where(WorkPlan.project_id == project_id)
            .order_by(WorkPlan.version.asc())
        )
        return list((await self.db.execute(stmt)).scalars().all())

    async def get_by_id(self, plan_id: UUID) -> Optional[WorkPlan]:
        stmt = select(WorkPlan).options(selectinload(WorkPlan.stages)).where(WorkPlan.id == plan_id)
        return (await self.db.execute(stmt)).scalar_one_or_none()

    async def get_max_version(self, project_id: UUID) -> int:
        stmt = select(func.coalesce(func.max(WorkPlan.version), 0)).where(
            WorkPlan.project_id == project_id,
        )
        return int((await self.db.execute(stmt)).scalar_one())

    async def create_plan(
        self,
        *,
        plan: WorkPlan,
        stages: List[WorkStage],
        supersede_revision_requested: bool,
    ) -> WorkPlan:
        if supersede_revision_requested:
            await self.db.execute(
                update(WorkPlan)
                .where(
                    WorkPlan.project_id == plan.project_id,
                    WorkPlan.status == PlanStatus.REVISION_REQUESTED,
                )
                .values(status=PlanStatus.SUPERSEDED),
            )
        self.db.add(plan)
        await self.db.flush()
        for stage in stages:
            stage.plan_id = plan.id
            self.db.add(stage)
        await self.db.commit()
        return await self.get_by_id(plan.id)

    async def replace_draft_plan(
        self,
        *,
        plan: WorkPlan,
        new_stages: List[WorkStage],
    ) -> WorkPlan:
        await self.db.execute(delete(WorkStage).where(WorkStage.plan_id == plan.id))
        for stage in new_stages:
            stage.plan_id = plan.id
            self.db.add(stage)
        await self.db.commit()
        return await self.get_by_id(plan.id)

    async def submit_plan(
        self,
        *,
        plan: WorkPlan,
        project: Project,
        now: datetime,
    ) -> WorkPlan:
        plan.status = PlanStatus.SUBMITTED
        plan.submitted_at = now
        project.status = ProjectStatus.PLAN_APPROVAL
        project.updated_at = now
        await self.db.commit()
        return await self.get_by_id(plan.id)

    async def decide_plan(
        self,
        *,
        plan: WorkPlan,
        project: Project,
        new_plan_status: PlanStatus,
        new_project_status: ProjectStatus,
        comment: Optional[str],
        now: datetime,
    ) -> WorkPlan:
        plan.status = new_plan_status
        plan.decided_at = now
        plan.decision_comment = comment
        project.status = new_project_status
        project.updated_at = now
        await self.db.commit()
        return await self.get_by_id(plan.id)

    async def get_stage_report_counts(self, stage_ids: List[UUID]) -> Dict[UUID, int]:
        if not stage_ids:
            return {}
        stmt = (
            select(WorkReport.stage_id, func.count(WorkReport.id))
            .where(WorkReport.stage_id.in_(stage_ids))
            .group_by(WorkReport.stage_id)
        )
        rows = (await self.db.execute(stmt)).all()
        return {stage_id: int(count) for stage_id, count in rows}
