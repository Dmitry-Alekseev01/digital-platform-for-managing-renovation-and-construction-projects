import uuid

import pytest
from fastapi.testclient import TestClient

from app.core.security import create_refresh_token
from app.models.enums import UserRole, UserStatus
from tests.conftest import FakeAsyncSession, add_test_user, auth_headers


def test_register_customer_success(client: TestClient) -> None:
    response = client.post(
        "/api/v1/auth/register",
        json={
            "displayName": "Анна Смирнова",
            "email": "Anna@Example.com",
            "password": "Password123",
            "role": "customer",
        },
    )
    assert response.status_code == 201
    data = response.json()

    assert data["tokenType"] == "Bearer"
    assert isinstance(data["expiresIn"], int) and data["expiresIn"] > 0
    assert data["accessToken"]
    assert data["refreshToken"]

    user = data["user"]
    assert uuid.UUID(user["id"])
    assert user["displayName"] == "Анна Смирнова"
    assert user["email"] == "anna@example.com"
    assert user["role"] == "customer"
    assert "createdAt" in user
    assert "hashed_password" not in user
    assert "password" not in user


def test_register_contractor_success(client: TestClient) -> None:
    response = client.post(
        "/api/v1/auth/register",
        json={
            "displayName": "Бригада Мастер",
            "email": "master@example.com",
            "password": "Password123",
            "role": "contractor",
        },
    )
    assert response.status_code == 201
    assert response.json()["user"]["role"] == "contractor"


def test_register_duplicate_email_case_insensitive_conflict(client: TestClient) -> None:
    payload = {
        "displayName": "User One",
        "email": "Duplicate@Example.com",
        "password": "Password123",
        "role": "customer",
    }
    first = client.post("/api/v1/auth/register", json=payload)
    assert first.status_code == 201

    second = client.post(
        "/api/v1/auth/register",
        json={**payload, "email": "duplicate@example.com"},
    )
    assert second.status_code == 409
    err = second.json()
    assert err["code"] == "resource_conflict"
    assert "message" in err


@pytest.mark.parametrize(
    ("field_name", "payload"),
    [
        (
            "role",
            {
                "displayName": "Admin Wannabe",
                "email": "admin@example.com",
                "password": "Password123",
                "role": "administrator",
            },
        ),
        (
            "role",
            {
                "displayName": "Moderator Wannabe",
                "email": "mod@example.com",
                "password": "Password123",
                "role": "moderator",
            },
        ),
        (
            "password",
            {
                "displayName": "Short Pass",
                "email": "short@example.com",
                "password": "123",
                "role": "customer",
            },
        ),
        (
            "email",
            {
                "displayName": "Bad Email",
                "email": "not-an-email",
                "password": "Password123",
                "role": "customer",
            },
        ),
        (
            "displayName",
            {
                "displayName": "",
                "email": "emptyname@example.com",
                "password": "Password123",
                "role": "customer",
            },
        ),
    ],
)
def test_register_validation_errors(
    client: TestClient,
    field_name: str,
    payload: dict,
) -> None:
    response = client.post("/api/v1/auth/register", json=payload)
    assert response.status_code == 422
    body = response.json()
    assert body["code"] == "validation_error"
    assert any(field_name in item["field"] for item in body["errors"])


def test_login_success_and_case_insensitive_email(
    client: TestClient,
    registered_customer: dict,
) -> None:
    _ = registered_customer
    response = client.post(
        "/api/v1/auth/login",
        json={
            "email": "CUSTOMER@EXAMPLE.COM",
            "password": "StrongPass123",
        },
    )
    assert response.status_code == 200
    data = response.json()
    assert data["accessToken"]
    assert data["refreshToken"]
    assert data["user"]["email"] == "customer@example.com"


def test_login_wrong_password_or_unknown_email(
    client: TestClient,
    registered_customer: dict,
) -> None:
    _ = registered_customer
    wrong_pass = client.post(
        "/api/v1/auth/login",
        json={"email": "customer@example.com", "password": "WrongPassword"},
    )
    assert wrong_pass.status_code == 401
    assert wrong_pass.json()["code"] == "unauthorized"

    unknown_user = client.post(
        "/api/v1/auth/login",
        json={"email": "nobody@example.com", "password": "StrongPass123"},
    )
    assert unknown_user.status_code == 401
    assert unknown_user.json()["code"] == "unauthorized"


def test_login_suspended_user_forbidden(
    client: TestClient,
    fake_db: FakeAsyncSession,
) -> None:
    add_test_user(
        fake_db,
        email="banned@example.com",
        password="StrongPass123",
        role=UserRole.CUSTOMER,
        status=UserStatus.SUSPENDED,
    )
    response = client.post(
        "/api/v1/auth/login",
        json={"email": "banned@example.com", "password": "StrongPass123"},
    )
    assert response.status_code == 403
    assert response.json()["code"] == "forbidden"


def test_refresh_tokens_success_and_failures(
    client: TestClient,
    fake_db: FakeAsyncSession,
    registered_customer: dict,
) -> None:
    refresh_ok = client.post(
        "/api/v1/auth/refresh",
        json={"refreshToken": registered_customer["refreshToken"]},
    )
    assert refresh_ok.status_code == 200
    tokens = refresh_ok.json()
    assert tokens["accessToken"]
    assert tokens["refreshToken"]
    assert tokens["tokenType"] == "Bearer"

    wrong_type = client.post(
        "/api/v1/auth/refresh",
        json={"refreshToken": registered_customer["accessToken"]},
    )
    assert wrong_type.status_code == 401

    ghost_refresh = create_refresh_token(str(uuid.uuid4()))
    ghost_resp = client.post(
        "/api/v1/auth/refresh",
        json={"refreshToken": ghost_refresh},
    )
    assert ghost_resp.status_code == 401

    suspended = add_test_user(
        fake_db,
        email="suspended-refresh@example.com",
        status=UserStatus.SUSPENDED,
    )
    suspended_resp = client.post(
        "/api/v1/auth/refresh",
        json={"refreshToken": create_refresh_token(str(suspended.id))},
    )
    assert suspended_resp.status_code == 403


def test_refresh_token_with_non_uuid_subject_unauthorized(client: TestClient) -> None:
    bad_refresh = create_refresh_token("not-a-uuid")
    resp = client.post(
        "/api/v1/auth/refresh",
        json={"refreshToken": bad_refresh},
    )
    assert resp.status_code == 401


def test_logout_requires_auth_and_accepts_optional_body(
    client: TestClient,
    registered_customer: dict,
) -> None:
    unauth = client.post("/api/v1/auth/logout")
    assert unauth.status_code == 401

    headers = auth_headers(registered_customer["accessToken"])
    without_body = client.post("/api/v1/auth/logout", headers=headers)
    assert without_body.status_code == 204

    with_body = client.post(
        "/api/v1/auth/logout",
        headers=headers,
        json={"refreshToken": registered_customer["refreshToken"]},
    )
    assert with_body.status_code == 204
