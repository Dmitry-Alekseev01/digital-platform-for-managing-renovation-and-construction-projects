import os
import uuid
from datetime import datetime
from typing import Any, Dict, Generator, Optional

import pytest
from fastapi.testclient import TestClient
from sqlalchemy.sql.elements import TextClause


def pytest_configure() -> None:
    os.environ.setdefault("SECRET_KEY", "test-secret-key-for-pytest-only-32chars")
    os.environ.setdefault("POSTGRES_USER", "test")
    os.environ.setdefault("POSTGRES_PASSWORD", "test")
    os.environ.setdefault("POSTGRES_DB", "test_db")


class FakeResult:
    def __init__(self, value: Any) -> None:
        self._value = value

    def scalar_one_or_none(self) -> Any:
        return self._value


class FakeAsyncSession:
    def __init__(self) -> None:
        self.users_by_id: Dict[uuid.UUID, Any] = {}
        self.fail_health_check: bool = False

    def add(self, obj: Any) -> None:
        from app.models.user import User

        if isinstance(obj, User):
            if obj.id is None:
                obj.id = uuid.uuid4()
            if obj.created_at is None:
                obj.created_at = datetime.utcnow()
            self.users_by_id[obj.id] = obj

    async def commit(self) -> None:
        return None

    async def refresh(self, obj: Any) -> None:
        from app.models.user import User

        if isinstance(obj, User):
            if obj.id is None:
                obj.id = uuid.uuid4()
            if obj.created_at is None:
                obj.created_at = datetime.utcnow()

    async def execute(self, stmt: Any) -> FakeResult:
        if isinstance(stmt, TextClause):
            if self.fail_health_check:
                raise RuntimeError("Database connection error")
            return FakeResult(1)

        clause = getattr(stmt, "whereclause", None)
        col_name = getattr(getattr(clause, "left", None), "key", None)
        value = getattr(getattr(clause, "right", None), "value", None)

        if col_name == "email":
            found = next((u for u in self.users_by_id.values() if u.email == value), None)
            return FakeResult(found)

        if col_name == "id":
            return FakeResult(self.users_by_id.get(value))

        return FakeResult(None)


@pytest.fixture()
def fake_db() -> FakeAsyncSession:
    return FakeAsyncSession()


@pytest.fixture()
def client(fake_db: FakeAsyncSession) -> Generator[TestClient, None, None]:
    from app.db.session import get_db
    from app.main import create_app

    app = create_app()

    async def override_get_db() -> Any:
        yield fake_db

    app.dependency_overrides[get_db] = override_get_db
    with TestClient(app) as test_client:
        yield test_client
    app.dependency_overrides.clear()


def add_test_user(
    fake_db: FakeAsyncSession,
    *,
    email: str,
    password: str = "StrongPass123",
    display_name: str = "Test User",
    role: Any = "customer",
    status: Any = "active",
) -> Any:
    from app.core.security import hash_password
    from app.models.enums import UserRole, UserStatus
    from app.models.user import User

    user = User(
        id=uuid.uuid4(),
        email=email.lower().strip(),
        hashed_password=hash_password(password),
        display_name=display_name,
        role=UserRole(role),
        status=UserStatus(status),
        created_at=datetime.utcnow(),
    )
    fake_db.add(user)
    return user


def register_user_via_api(
    client: TestClient,
    *,
    email: str = "customer@example.com",
    password: str = "StrongPass123",
    display_name: str = "Иван Заказчик",
    role: str = "customer",
) -> Dict[str, Any]:
    response = client.post(
        "/api/v1/auth/register",
        json={
            "displayName": display_name,
            "email": email,
            "password": password,
            "role": role,
        },
    )
    assert response.status_code == 201, response.text
    return response.json()


def auth_headers(access_token: str) -> Dict[str, str]:
    return {"Authorization": f"Bearer {access_token}"}


@pytest.fixture()
def registered_customer(client: TestClient) -> Dict[str, Any]:
    return register_user_via_api(
        client,
        email="customer@example.com",
        display_name="Иван Заказчик",
        role="customer",
    )


@pytest.fixture()
def registered_contractor(client: TestClient) -> Dict[str, Any]:
    return register_user_via_api(
        client,
        email="contractor@example.com",
        display_name="Петр Мастер",
        role="contractor",
    )


def get_registered_user_id(auth_data: Dict[str, Any]) -> Optional[uuid.UUID]:
    return uuid.UUID(auth_data["user"]["id"])
