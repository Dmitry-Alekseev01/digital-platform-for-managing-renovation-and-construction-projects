from datetime import datetime
from typing import List, Optional
from uuid import UUID

from pydantic import Field

from app.models.enums import ProjectStatus
from app.schemas.common import CamelModel, MediaReference, Pagination
from app.schemas.user import UserPublic


class ProjectCreateRequest(CamelModel):
    title: str = Field(min_length=3, max_length=160)
    description: str = Field(min_length=1, max_length=10000)
    object_details: str = Field(alias="objectDetails", min_length=1, max_length=5000)
    photo_media_ids: List[UUID] = Field(
        default_factory=list,
        alias="photoMediaIds",
        max_length=30,
    )


class ProjectUpdateRequest(CamelModel):
    title: Optional[str] = Field(default=None, min_length=3, max_length=160)
    description: Optional[str] = Field(default=None, min_length=1, max_length=10000)
    object_details: Optional[str] = Field(
        default=None,
        alias="objectDetails",
        min_length=1,
        max_length=5000,
    )
    photo_media_ids: Optional[List[UUID]] = Field(
        default=None,
        alias="photoMediaIds",
        max_length=30,
    )


class ProjectOut(CamelModel):
    id: UUID
    title: str
    description: str
    object_details: str = Field(alias="objectDetails")
    customer: UserPublic
    selected_contractor: Optional[UserPublic] = Field(
        default=None,
        alias="selectedContractor",
    )
    status: ProjectStatus
    photos: List[MediaReference]
    response_count: int = Field(default=0, alias="responseCount", ge=0)
    current_plan_id: Optional[UUID] = Field(default=None, alias="currentPlanId")
    created_at: datetime = Field(alias="createdAt")
    updated_at: datetime = Field(alias="updatedAt")
    published_at: Optional[datetime] = Field(default=None, alias="publishedAt")
    completed_at: Optional[datetime] = Field(default=None, alias="completedAt")


class ProjectPage(CamelModel):
    items: List[ProjectOut]
    pagination: Pagination
