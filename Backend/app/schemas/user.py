from datetime import datetime
from typing import Optional
from uuid import UUID

from pydantic import EmailStr, Field

from app.models.enums import UserRole
from app.schemas.common import CamelModel, MediaReference


class UserPublic(CamelModel):
    id: UUID
    display_name: str = Field(alias="displayName", max_length=120)
    role: UserRole
    avatar: Optional[MediaReference] = None
    review_count: Optional[int] = Field(default=None, alias="reviewCount")
    average_rating: Optional[float] = Field(default=None, alias="averageRating")


class UserPrivate(UserPublic):
    email: EmailStr
    created_at: datetime = Field(alias="createdAt")


class UserProfileUpdate(CamelModel):
    display_name: Optional[str] = Field(
        default=None,
        alias="displayName",
        min_length=1,
        max_length=120,
    )
    avatar_media_id: Optional[UUID] = Field(default=None, alias="avatarMediaId")
