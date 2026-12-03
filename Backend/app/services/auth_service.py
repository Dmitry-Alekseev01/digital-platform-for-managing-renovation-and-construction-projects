from uuid import UUID

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import settings
from app.core.exceptions import ConflictError, ForbiddenError, NotFoundError, UnauthorizedError
from app.core.security import (
    create_access_token,
    create_refresh_token,
    decode_token,
    hash_password,
    verify_password,
)
from app.models.enums import UserRole, UserStatus
from app.models.user import User
from app.schemas.auth import AuthResponse, AuthTokens, LoginRequest, RegisterRequest
from app.schemas.user import UserPrivate, UserProfileUpdate


def _build_tokens(user: User) -> AuthTokens:
    return AuthTokens(
        access_token=create_access_token(str(user.id), user.role.value),
        refresh_token=create_refresh_token(str(user.id)),
        token_type="Bearer",
        expires_in=settings.ACCESS_TOKEN_EXPIRE_MINUTES * 60,
    )


async def register_user(db: AsyncSession, payload: RegisterRequest) -> AuthResponse:
    normalized_email = payload.email.lower().strip()
    existing = await db.execute(select(User).where(User.email == normalized_email))
    if existing.scalar_one_or_none() is not None:
        raise ConflictError("Пользователь с таким email уже зарегистрирован")

    user = User(
        email=normalized_email,
        hashed_password=hash_password(payload.password),
        display_name=payload.display_name.strip(),
        role=UserRole(payload.role),
        status=UserStatus.ACTIVE,
    )
    db.add(user)
    await db.commit()
    await db.refresh(user)

    tokens = _build_tokens(user)
    return AuthResponse(
        **tokens.model_dump(),
        user=UserPrivate.model_validate(user),
    )


async def authenticate_user(db: AsyncSession, payload: LoginRequest) -> AuthResponse:
    normalized_email = payload.email.lower().strip()
    result = await db.execute(select(User).where(User.email == normalized_email))
    user = result.scalar_one_or_none()

    if user is None or not verify_password(payload.password, user.hashed_password):
        raise UnauthorizedError("Неверный email или пароль")

    if user.status == UserStatus.SUSPENDED:
        raise ForbiddenError("Учетная запись ограничена")

    tokens = _build_tokens(user)
    return AuthResponse(
        **tokens.model_dump(),
        user=UserPrivate.model_validate(user),
    )


async def refresh_user_tokens(db: AsyncSession, refresh_token: str) -> AuthTokens:
    payload = decode_token(refresh_token, expected_type="refresh")
    if payload is None:
        raise UnauthorizedError("Недействительный или истекший refresh token")

    try:
        user_id = UUID(payload["sub"])
    except ValueError as exc:
        raise UnauthorizedError("Некорректный токен") from exc

    result = await db.execute(select(User).where(User.id == user_id))
    user = result.scalar_one_or_none()
    if user is None:
        raise UnauthorizedError("Пользователь не найден")

    if user.status == UserStatus.SUSPENDED:
        raise ForbiddenError("Учетная запись ограничена")

    return _build_tokens(user)


async def get_user_by_id(db: AsyncSession, user_id: UUID) -> User:
    result = await db.execute(select(User).where(User.id == user_id))
    user = result.scalar_one_or_none()
    if user is None:
        raise NotFoundError("Пользователь не найден")
    return user


async def update_user_profile(
    db: AsyncSession,
    user: User,
    payload: UserProfileUpdate,
) -> User:
    if payload.display_name is not None:
        user.display_name = payload.display_name.strip()

    await db.commit()
    await db.refresh(user)
    return user
