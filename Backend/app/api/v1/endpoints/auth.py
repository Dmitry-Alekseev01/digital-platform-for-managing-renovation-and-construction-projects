from fastapi import APIRouter, Body, Depends, status
from sqlalchemy.ext.asyncio import AsyncSession

from app.api.dependencies import get_current_user
from app.db.session import get_db
from app.models.user import User
from app.schemas.auth import (
    AuthResponse,
    AuthTokens,
    LoginRequest,
    LogoutRequest,
    RefreshRequest,
    RegisterRequest,
)
from app.services import auth_service

router = APIRouter(prefix="/auth", tags=["Auth"])


@router.post(
    "/register",
    response_model=AuthResponse,
    status_code=status.HTTP_201_CREATED,
    summary="Зарегистрировать заказчика или исполнителя",
)
async def register(
    payload: RegisterRequest,
    db: AsyncSession = Depends(get_db),
) -> AuthResponse:
    return await auth_service.register_user(db, payload)


@router.post(
    "/login",
    response_model=AuthResponse,
    summary="Войти в систему",
)
async def login(
    payload: LoginRequest,
    db: AsyncSession = Depends(get_db),
) -> AuthResponse:
    return await auth_service.authenticate_user(db, payload)


@router.post(
    "/refresh",
    response_model=AuthTokens,
    summary="Обновить пару токенов",
)
async def refresh_tokens(
    payload: RefreshRequest,
    db: AsyncSession = Depends(get_db),
) -> AuthTokens:
    return await auth_service.refresh_user_tokens(db, payload.refresh_token)


@router.post(
    "/logout",
    status_code=status.HTTP_204_NO_CONTENT,
    summary="Завершить текущую сессию",
)
async def logout(
    payload: LogoutRequest | None = Body(default=None),
    _: User = Depends(get_current_user),
) -> None:
    # На этапе базовой реализации JWT является stateless;
    # отзыв refresh-токена будет добавлен при подключении Redis.
    _ = payload
    return None
