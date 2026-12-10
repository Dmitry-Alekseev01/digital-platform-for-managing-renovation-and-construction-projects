import os
import uuid
from datetime import datetime, timezone
from typing import Any, Dict, Generator, List, Optional, Tuple

import pytest
from fastapi.testclient import TestClient
from sqlalchemy.sql.elements import TextClause


def pytest_configure() -> None:
    os.environ.setdefault("SECRET_KEY", "test-secret-key-for-pytest-only-32chars")
    os.environ.setdefault("POSTGRES_USER", "test")
    os.environ.setdefault("POSTGRES_PASSWORD", "test")
    os.environ.setdefault("POSTGRES_DB", "test_db")


def utcnow_naive() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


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
                obj.created_at = utcnow_naive()
            self.users_by_id[obj.id] = obj

    async def commit(self) -> None:
        return None

    async def refresh(self, obj: Any) -> None:
        from app.models.user import User

        if isinstance(obj, User):
            if obj.id is None:
                obj.id = uuid.uuid4()
            if obj.created_at is None:
                obj.created_at = utcnow_naive()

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


class InMemoryProjectRepository:
    def __init__(self, fake_db: FakeAsyncSession) -> None:
        self.fake_db = fake_db
        self.items: Dict[uuid.UUID, Any] = {}
        self.media_items: Dict[uuid.UUID, Any] = {}
        self.response_counts: Dict[uuid.UUID, int] = {}

    async def create(self, project: Any) -> Any:
        if project.id is None:
            project.id = uuid.uuid4()
        now = utcnow_naive()
        if project.created_at is None:
            project.created_at = now
        if project.updated_at is None:
            project.updated_at = now
        self.items[project.id] = project
        return project

    async def save(self, project: Any) -> Any:
        self.items[project.id] = project
        return project

    async def get_by_id(self, project_id: uuid.UUID) -> Optional[Any]:
        return self.items.get(project_id)

    async def list_by_participant(
        self,
        *,
        user_id: uuid.UUID,
        as_customer: bool,
        status_filter: Optional[Any],
        page: int,
        page_size: int,
    ) -> Tuple[List[Any], int]:
        filtered = [
            p
            for p in self.items.values()
            if (p.customer_id == user_id if as_customer else p.contractor_id == user_id)
            and (status_filter is None or p.status == status_filter)
        ]
        filtered.sort(key=lambda p: p.created_at, reverse=True)
        total = len(filtered)
        start = (page - 1) * page_size
        return filtered[start : start + page_size], total

    async def list_available(
        self,
        *,
        search: Optional[str],
        page: int,
        page_size: int,
    ) -> Tuple[List[Any], int]:
        from app.models.enums import ProjectStatus

        q = search.strip().lower() if search else None
        filtered = [
            p
            for p in self.items.values()
            if p.status == ProjectStatus.PUBLISHED
            and (q is None or q in p.title.lower() or q in p.description.lower())
        ]
        filtered.sort(key=lambda p: p.created_at, reverse=True)
        total = len(filtered)
        start = (page - 1) * page_size
        return filtered[start : start + page_size], total

    async def get_response_counts(self, project_ids: List[uuid.UUID]) -> Dict[uuid.UUID, int]:
        return {pid: self.response_counts.get(pid, 0) for pid in project_ids}

    async def get_users_map(self, user_ids: List[uuid.UUID]) -> Dict[uuid.UUID, Any]:
        return {
            uid: self.fake_db.users_by_id[uid]
            for uid in user_ids
            if uid in self.fake_db.users_by_id
        }

    async def get_media_map(self, media_ids: List[uuid.UUID]) -> Dict[uuid.UUID, Any]:
        return {mid: self.media_items[mid] for mid in media_ids if mid in self.media_items}


class InMemoryMasterRepository:
    def __init__(self, fake_db: FakeAsyncSession) -> None:
        self.fake_db = fake_db
        self.profiles_by_user: Dict[uuid.UUID, Any] = {}
        self.services: Dict[uuid.UUID, Any] = {}
        self.media_ids: set[uuid.UUID] = set()
        self.completed_works: Dict[uuid.UUID, List[dict]] = {}
        self.review_stats: Dict[uuid.UUID, Tuple[int, Optional[float]]] = {}

    async def get_profile_by_user_id(self, user_id: uuid.UUID) -> Optional[Any]:
        return self.profiles_by_user.get(user_id)

    async def save_profile(self, profile: Any) -> Any:
        if profile.id is None:
            profile.id = uuid.uuid4()
        now = utcnow_naive()
        if profile.created_at is None:
            profile.created_at = now
        if profile.updated_at is None:
            profile.updated_at = now
        self.profiles_by_user[profile.user_id] = profile
        return profile

    async def get_user_by_id(self, user_id: uuid.UUID) -> Optional[Any]:
        return self.fake_db.users_by_id.get(user_id)

    async def media_exists(self, media_id: uuid.UUID) -> bool:
        return media_id in self.media_ids

    async def create_service(self, service: Any) -> Any:
        if service.id is None:
            service.id = uuid.uuid4()
        now = utcnow_naive()
        if service.created_at is None:
            service.created_at = now
        if service.updated_at is None:
            service.updated_at = now
        self.services[service.id] = service
        return service

    async def save_service(self, service: Any) -> Any:
        self.services[service.id] = service
        return service

    async def delete_service(self, service: Any) -> None:
        self.services.pop(service.id, None)

    async def get_service_by_id(self, service_id: uuid.UUID) -> Optional[Any]:
        return self.services.get(service_id)

    async def list_master_services(
        self,
        master_id: uuid.UUID,
        *,
        include_hidden: bool,
    ) -> List[Any]:
        items = [
            s
            for s in self.services.values()
            if s.master_id == master_id and (include_hidden or not s.is_hidden)
        ]
        items.sort(key=lambda s: s.created_at, reverse=True)
        return items

    async def count_master_services(self, master_id: uuid.UUID) -> int:
        return sum(1 for s in self.services.values() if s.master_id == master_id)

    async def list_catalog(
        self,
        *,
        search: Optional[str],
        category: Optional[str],
        city: Optional[str],
        page: int,
        page_size: int,
    ) -> Tuple[List[Tuple[Any, Any, Any]], int]:
        from app.models.enums import UserStatus

        words = search.strip().lower().split() if search and search.strip() else []
        rows: List[Tuple[Any, Any, Any]] = []
        for svc in self.services.values():
            if svc.is_hidden:
                continue
            user = self.fake_db.users_by_id.get(svc.master_id)
            profile = self.profiles_by_user.get(svc.master_id)
            if not user or not profile or user.status != UserStatus.ACTIVE:
                continue
            if category and svc.category != category:
                continue
            if city and profile.city != city:
                continue
            haystack = " ".join(
                [svc.title, svc.category, svc.description, user.display_name]
            ).lower()
            if all(w in haystack for w in words):
                rows.append((svc, user, profile))

        rows.sort(key=lambda item: item[0].created_at, reverse=True)
        total = len(rows)
        start = (page - 1) * page_size
        return rows[start : start + page_size], total

    async def get_review_stats(
        self,
        master_ids: List[uuid.UUID],
    ) -> Dict[uuid.UUID, Tuple[int, Optional[float]]]:
        return {mid: self.review_stats[mid] for mid in master_ids if mid in self.review_stats}

    async def get_completed_works(self, master_id: uuid.UUID) -> List[dict]:
        return self.completed_works.get(master_id, [])


@pytest.fixture()
def fake_db() -> FakeAsyncSession:
    return FakeAsyncSession()


@pytest.fixture()
def fake_project_repo(fake_db: FakeAsyncSession) -> InMemoryProjectRepository:
    return InMemoryProjectRepository(fake_db)


@pytest.fixture()
def fake_master_repo(fake_db: FakeAsyncSession) -> InMemoryMasterRepository:
    return InMemoryMasterRepository(fake_db)


@pytest.fixture()
def client(
    fake_db: FakeAsyncSession,
    fake_project_repo: InMemoryProjectRepository,
    fake_master_repo: InMemoryMasterRepository,
) -> Generator[TestClient, None, None]:
    from app.api.dependencies import get_master_repository, get_project_repository
    from app.db.session import get_db
    from app.main import create_app

    app = create_app()

    async def override_get_db() -> Any:
        yield fake_db

    app.dependency_overrides[get_db] = override_get_db
    app.dependency_overrides[get_project_repository] = lambda: fake_project_repo
    app.dependency_overrides[get_master_repository] = lambda: fake_master_repo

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
        created_at=utcnow_naive(),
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
