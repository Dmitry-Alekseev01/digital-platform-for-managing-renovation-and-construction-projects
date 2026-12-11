from datetime import date, datetime
from typing import List, Literal, Optional
from uuid import UUID

from pydantic import Field, model_validator

from app.models.enums import PlanStatus, StageStatus
from app.schemas.common import CamelModel, Money


class WorkStageInput(CamelModel):
    title: str = Field(min_length=1, max_length=160)
    description: str = Field(max_length=5000)
    planned_start_date: date = Field(alias="plannedStartDate")
    planned_end_date: date = Field(alias="plannedEndDate")
    estimated_cost: Money = Field(alias="estimatedCost")

    @model_validator(mode="after")
    def validate_dates(self) -> "WorkStageInput":
        if self.planned_end_date < self.planned_start_date:
            raise ValueError("Дата окончания этапа не может быть раньше даты начала")
        return self


class WorkStageOut(WorkStageInput):
    id: UUID
    status: StageStatus
    actual_cost: Optional[Money] = Field(default=None, alias="actualCost")
    reports_count: int = Field(default=0, alias="reportsCount", ge=0)


class WorkPlanUpsertRequest(CamelModel):
    works_description: str = Field(
        alias="worksDescription",
        min_length=1,
        max_length=10000,
    )
    planned_start_date: date = Field(alias="plannedStartDate")
    planned_end_date: date = Field(alias="plannedEndDate")
    estimated_cost: Money = Field(alias="estimatedCost")
    stages: List[WorkStageInput] = Field(min_length=1)

    @model_validator(mode="after")
    def validate_dates(self) -> "WorkPlanUpsertRequest":
        if self.planned_end_date < self.planned_start_date:
            raise ValueError("Дата окончания плана не может быть раньше даты начала")
        return self


class WorkPlanOut(CamelModel):
    id: UUID
    project_id: UUID = Field(alias="projectId")
    version: int = Field(ge=1)
    works_description: str = Field(alias="worksDescription")
    planned_start_date: date = Field(alias="plannedStartDate")
    planned_end_date: date = Field(alias="plannedEndDate")
    estimated_cost: Money = Field(alias="estimatedCost")
    status: PlanStatus
    stages: List[WorkStageOut]
    submitted_at: Optional[datetime] = Field(default=None, alias="submittedAt")
    decided_at: Optional[datetime] = Field(default=None, alias="decidedAt")
    decision_comment: Optional[str] = Field(default=None, alias="decisionComment")
    created_at: datetime = Field(alias="createdAt")


class WorkPlanListResponse(CamelModel):
    items: List[WorkPlanOut]


class PlanDecisionRequest(CamelModel):
    decision: Literal["approve", "request_revision"]
    comment: Optional[str] = Field(default=None, max_length=5000)

    @model_validator(mode="after")
    def validate_comment_on_revision(self) -> "PlanDecisionRequest":
        if self.decision == "request_revision":
            if not self.comment or not self.comment.strip():
                raise ValueError("При возврате плана на доработку необходимо указать замечания")
        return self
