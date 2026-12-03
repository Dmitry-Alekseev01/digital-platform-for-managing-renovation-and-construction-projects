from uuid import UUID

from fastapi import APIRouter, Depends
from sqlalchemy.ext.asyncio import AsyncSession

from app.api.dependencies import get_current_user
from app.core.exceptions import AppException
from app.db.session import get_db
from app.models.user import User
from app.schemas.user import UserPrivate, UserProfileUpdate, UserPublic
from app.services import auth_service

router = APIRouter(prefix="/users", tags=["Profile"])


@router.get(
    "/me",
    response_model=UserPrivate,
    summary="Получить профиль текущего пользователя",
)
async def get_me(current_user: User = Depends(get_current_user)) -> UserPrivate:
    return UserPrivate.model_validate(current_user)


@router.patch(
    "/me",
    response_model=UserPrivate,
    summary="Изменить профиль текущего пользователя",
)
async def update_me(
    payload: UserProfileUpdate,
    current_user: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> UserPrivate:
    if payload.display_name is None and payload.avatar_media_id is None:
        raise AppException(
            status_code=422,
            code="validation_error",
            message="Не переданы поля для обновления",
        )
    updated_user = await auth_service.update_user_profile(db, current_user, payload)
    return UserPrivate.model_validate(updated_user)


@router.get(
    "/{user_id}",
    response_model=UserPublic,
    summary="Получить публичный профиль пользователя",
)
async def get_public_profile(
    user_id: UUID,
    _: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> UserPublic:
    user = await auth_service.get_user_by_id(db, user_id)
    return UserPublic.model_validate(user)
