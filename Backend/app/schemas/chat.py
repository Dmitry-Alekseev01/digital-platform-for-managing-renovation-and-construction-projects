from datetime import datetime
from typing import List, Literal, Optional
from uuid import UUID

from pydantic import Field, field_validator

from app.models.enums import ProjectStatus
from app.schemas.common import CamelModel, Pagination
from app.schemas.user import UserPublic

ChatFolder = Literal["offers", "work", "archive"]


class ChatMessageCreateRequest(CamelModel):
    body: str = Field(min_length=1, max_length=4000)

    @field_validator("body")
    @classmethod
    def validate_not_blank(cls, value: str) -> str:
        stripped = value.strip()
        if not stripped:
            raise ValueError("Сообщение не может быть пустым")
        return stripped


class ChatMessageOut(CamelModel):
    id: UUID
    project_id: UUID = Field(alias="projectId")
    contractor_id: UUID = Field(alias="contractorId")
    sender_id: UUID = Field(alias="senderId")
    is_mine: bool = Field(alias="isMine")
    body: str
    is_read: bool = Field(alias="isRead")
    created_at: datetime = Field(alias="createdAt")


class ChatThreadSummaryOut(CamelModel):
    project_id: UUID = Field(alias="projectId")
    project_title: str = Field(alias="projectTitle")
    project_status: ProjectStatus = Field(alias="projectStatus")
    contractor_id: UUID = Field(alias="contractorId")
    peer: UserPublic
    folder: ChatFolder
    can_send_message: bool = Field(alias="canSendMessage")
    unread_count: int = Field(alias="unreadCount", ge=0)
    last_message: Optional[ChatMessageOut] = Field(default=None, alias="lastMessage")
    last_activity_at: datetime = Field(alias="lastActivityAt")


class ChatUnreadByFolder(CamelModel):
    offers: int = Field(default=0, ge=0)
    work: int = Field(default=0, ge=0)
    archive: int = Field(default=0, ge=0)


class ChatListResponse(CamelModel):
    items: List[ChatThreadSummaryOut]
    unread_by_folder: ChatUnreadByFolder = Field(alias="unreadByFolder")


class ChatMessagesResponse(CamelModel):
    thread: ChatThreadSummaryOut
    items: List[ChatMessageOut]
    pagination: Pagination


class ChatMarkReadResponse(CamelModel):
    marked_count: int = Field(alias="markedCount", ge=0)
