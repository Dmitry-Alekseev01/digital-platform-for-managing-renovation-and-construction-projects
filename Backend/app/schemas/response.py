from datetime import datetime
from typing import List
from uuid import UUID

from pydantic import Field

from app.models.enums import ResponseStatus
from app.schemas.common import CamelModel, Pagination
from app.schemas.user import UserPublic


class ProjectResponseCreateRequest(CamelModel):
    message: str = Field(min_length=1, max_length=5000)


class ProjectResponseOut(CamelModel):
    id: UUID
    project_id: UUID = Field(alias="projectId")
    contractor: UserPublic
    message: str
    status: ResponseStatus
    created_at: datetime = Field(alias="createdAt")


class ResponsePage(CamelModel):
    items: List[ProjectResponseOut]
    pagination: Pagination
