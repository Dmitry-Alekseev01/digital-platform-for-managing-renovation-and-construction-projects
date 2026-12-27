from typing import Callable
from uuid import UUID

from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.exceptions import ForbiddenError, UnauthorizedError
from app.core.security import decode_token
from app.db.session import get_db
from app.models.enums import UserRole, UserStatus
from app.models.user import User
from app.repositories.chat_repository import ChatRepository
from app.repositories.master_repository import MasterRepository
from app.repositories.plan_repository import PlanRepository
from app.repositories.project_repository import ProjectRepository
from app.repositories.response_repository import ResponseRepository

bearer_scheme = HTTPBearer(auto_error=False)


async def get_current_user(
    credentials: HTTPAuthorizationCredentials = Depends(bearer_scheme),
    db: AsyncSession = Depends(get_db),
) -> User:
    if credentials is None or credentials.scheme.lower() != "bearer":
        raise UnauthorizedError("Требуется Bearer-токен")

    payload = decode_token(credentials.credentials, expected_type="access")
    if payload is None:
        raise UnauthorizedError("Токен недействителен или истек")

    try:
        user_id = UUID(payload["sub"])
    except ValueError as exc:
        raise UnauthorizedError("Некорректный идентификатор в токене") from exc

    result = await db.execute(select(User).where(User.id == user_id))
    user = result.scalar_one_or_none()
    if user is None:
        raise UnauthorizedError("Пользователь не найден")

    if user.status == UserStatus.SUSPENDED:
        raise ForbiddenError("Доступ учетной записи ограничен")

    return user


def require_roles(*roles: UserRole) -> Callable[[User], User]:
    async def role_checker(current_user: User = Depends(get_current_user)) -> User:
        if current_user.role not in roles:
            raise ForbiddenError("Недостаточно прав для выполнения операции")
        return current_user

    return role_checker


def get_project_repository(db: AsyncSession = Depends(get_db)) -> ProjectRepository:
    return ProjectRepository(db)


def get_master_repository(db: AsyncSession = Depends(get_db)) -> MasterRepository:
    return MasterRepository(db)


def get_response_repository(db: AsyncSession = Depends(get_db)) -> ResponseRepository:
    return ResponseRepository(db)


def get_plan_repository(db: AsyncSession = Depends(get_db)) -> PlanRepository:
    return PlanRepository(db)


def get_chat_repository(db: AsyncSession = Depends(get_db)) -> ChatRepository:
    return ChatRepository(db)
