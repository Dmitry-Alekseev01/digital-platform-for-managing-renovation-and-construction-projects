import asyncio
import uuid

import pytest
from fastapi.testclient import TestClient

from app.api.dependencies import require_roles
from app.core.exceptions import ForbiddenError
from app.core.security import create_access_token
from app.models.enums import UserRole, UserStatus
from tests.conftest import FakeAsyncSession, add_test_user, auth_headers


def test_get_me_success(client: TestClient, registered_customer: dict) -> None:
    response = client.get(
        "/api/v1/users/me",
        headers=auth_headers(registered_customer["accessToken"]),
    )
    assert response.status_code == 200
    data = response.json()
    assert data["id"] == registered_customer["user"]["id"]
    assert data["email"] == "customer@example.com"
    assert data["displayName"] == "Иван Заказчик"
    assert data["role"] == "customer"


def test_get_me_auth_errors(
    client: TestClient,
    fake_db: FakeAsyncSession,
    registered_customer: dict,
) -> None:
    no_header = client.get("/api/v1/users/me")
    assert no_header.status_code == 401

    bad_token = client.get("/api/v1/users/me", headers=auth_headers("invalid-token"))
    assert bad_token.status_code == 401

    refresh_as_access = client.get(
        "/api/v1/users/me",
        headers=auth_headers(registered_customer["refreshToken"]),
    )
    assert refresh_as_access.status_code == 401

    user_id = uuid.UUID(registered_customer["user"]["id"])
    fake_db.users_by_id[user_id].status = UserStatus.SUSPENDED
    suspended_resp = client.get(
        "/api/v1/users/me",
        headers=auth_headers(registered_customer["accessToken"]),
    )
    assert suspended_resp.status_code == 403

    deleted_resp = client.get(
        "/api/v1/users/me",
        headers=auth_headers(create_access_token(str(uuid.uuid4()), "customer")),
    )
    assert deleted_resp.status_code == 401


def test_get_me_non_uuid_subject_unauthorized(client: TestClient) -> None:
    bad_token = create_access_token("not-a-uuid", "customer")
    resp = client.get("/api/v1/users/me", headers=auth_headers(bad_token))
    assert resp.status_code == 401


def test_patch_me_updates_display_name_and_validates(
    client: TestClient,
    registered_customer: dict,
) -> None:
    headers = auth_headers(registered_customer["accessToken"])

    update_resp = client.patch(
        "/api/v1/users/me",
        headers=headers,
        json={"displayName": "Иван Петров"},
    )
    assert update_resp.status_code == 200
    assert update_resp.json()["displayName"] == "Иван Петров"

    me_resp = client.get("/api/v1/users/me", headers=headers)
    assert me_resp.status_code == 200
    assert me_resp.json()["displayName"] == "Иван Петров"

    empty_body = client.patch("/api/v1/users/me", headers=headers, json={})
    assert empty_body.status_code == 422
    assert empty_body.json()["code"] == "validation_error"

    blank_name = client.patch(
        "/api/v1/users/me",
        headers=headers,
        json={"displayName": ""},
    )
    assert blank_name.status_code == 422


def test_get_public_profile_hides_private_fields(
    client: TestClient,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    contractor_id = registered_contractor["user"]["id"]
    response = client.get(
        f"/api/v1/users/{contractor_id}",
        headers=auth_headers(registered_customer["accessToken"]),
    )
    assert response.status_code == 200
    data = response.json()

    assert data["id"] == contractor_id
    assert data["displayName"] == "Петр Мастер"
    assert data["role"] == "contractor"
    assert "email" not in data
    assert "createdAt" not in data


def test_get_public_profile_not_found_and_validation(
    client: TestClient,
    registered_customer: dict,
) -> None:
    headers = auth_headers(registered_customer["accessToken"])

    not_found = client.get(f"/api/v1/users/{uuid.uuid4()}", headers=headers)
    assert not_found.status_code == 404
    assert not_found.json()["code"] == "not_found"

    invalid_uuid = client.get("/api/v1/users/not-a-uuid", headers=headers)
    assert invalid_uuid.status_code == 422


def test_require_roles_dependency(fake_db: FakeAsyncSession) -> None:
    admin = add_test_user(fake_db, email="admin@example.com", role=UserRole.ADMINISTRATOR)
    customer = add_test_user(fake_db, email="cust@example.com", role=UserRole.CUSTOMER)

    checker = require_roles(UserRole.ADMINISTRATOR, UserRole.MODERATOR)

    allowed = asyncio.run(checker(current_user=admin))
    assert allowed.id == admin.id

    with pytest.raises(ForbiddenError):
        asyncio.run(checker(current_user=customer))
