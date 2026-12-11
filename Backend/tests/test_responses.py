import uuid

from fastapi.testclient import TestClient

from app.models.enums import ProjectStatus, UserRole
from tests.conftest import (
    FakeAsyncSession,
    InMemoryProjectRepository,
    InMemoryResponseRepository,
    add_test_user,
    auth_headers,
    register_user_via_api,
)


def _create_published_project(client: TestClient, cust_token: str) -> str:
    headers = auth_headers(cust_token)
    created = client.post(
        "/api/v1/projects",
        headers=headers,
        json={
            "title": "Перенести розетки под новую кухню",
            "description": "Нужно перенести четыре точки по схеме мебели",
            "objectDetails": "Москва, кухня 12 кв.м",
        },
    ).json()
    published = client.post(f"/api/v1/projects/{created['id']}/publish", headers=headers)
    assert published.status_code == 200
    return created["id"]


def test_create_response_constraints_and_permissions(
    client: TestClient,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    contr_headers = auth_headers(registered_contractor["accessToken"])

    draft = client.post(
        "/api/v1/projects",
        headers=cust_headers,
        json={
            "title": "Черновик",
            "description": "Описание",
            "objectDetails": "Объект",
        },
    ).json()
    draft_resp = client.post(
        f"/api/v1/projects/{draft['id']}/responses",
        headers=contr_headers,
        json={"message": "Готов взяться"},
    )
    assert draft_resp.status_code == 409

    project_id = _create_published_project(client, registered_customer["accessToken"])
    cust_attempt = client.post(
        f"/api/v1/projects/{project_id}/responses",
        headers=cust_headers,
        json={"message": "Сам себе"},
    )
    assert cust_attempt.status_code == 403

    missing = client.post(
        f"/api/v1/projects/{uuid.uuid4()}/responses",
        headers=contr_headers,
        json={"message": "Готов"},
    )
    assert missing.status_code == 404

    ok = client.post(
        f"/api/v1/projects/{project_id}/responses",
        headers=contr_headers,
        json={"message": "Могу приехать утром, 4 200 ₽"},
    )
    assert ok.status_code == 201, ok.text
    data = ok.json()
    assert data["projectId"] == project_id
    assert data["status"] == "pending"
    assert data["contractor"]["id"] == registered_contractor["user"]["id"]

    dup = client.post(
        f"/api/v1/projects/{project_id}/responses",
        headers=contr_headers,
        json={"message": "Второй раз"},
    )
    assert dup.status_code == 409

    proj_card = client.get(f"/api/v1/projects/{project_id}", headers=cust_headers).json()
    assert proj_card["responseCount"] == 1


def test_list_get_and_select_contractor_flow(
    client: TestClient,
    fake_response_repo: InMemoryResponseRepository,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    c1_headers = auth_headers(registered_contractor["accessToken"])
    c2 = register_user_via_api(
        client,
        email="contractor2@example.com",
        display_name="Анна Соколова",
        role="contractor",
    )
    c2_headers = auth_headers(c2["accessToken"])
    other_cust = register_user_via_api(
        client,
        email="other-buyer@example.com",
        display_name="Чужой Заказчик",
        role="customer",
    )

    project_id = _create_published_project(client, registered_customer["accessToken"])

    r1 = client.post(
        f"/api/v1/projects/{project_id}/responses",
        headers=c1_headers,
        json={"message": "Могу в четверг, 4 200 ₽"},
    ).json()
    r2 = client.post(
        f"/api/v1/projects/{project_id}/responses",
        headers=c2_headers,
        json={"message": "Могу в среду, 4 800 ₽"},
    ).json()

    fake_response_repo.review_stats[uuid.UUID(c2["user"]["id"])] = (2, 5.0)

    assert (
        client.get(f"/api/v1/projects/{project_id}/responses", headers=c1_headers).status_code
        == 403
    )
    assert (
        client.get(
            f"/api/v1/projects/{project_id}/responses",
            headers=auth_headers(other_cust["accessToken"]),
        ).status_code
        == 403
    )

    listed = client.get(f"/api/v1/projects/{project_id}/responses", headers=cust_headers)
    assert listed.status_code == 200
    assert listed.json()["pagination"]["total"] == 2

    assert (
        client.get(
            f"/api/v1/projects/{project_id}/responses/{r1['id']}",
            headers=c1_headers,
        ).status_code
        == 200
    )
    assert (
        client.get(
            f"/api/v1/projects/{project_id}/responses/{r1['id']}",
            headers=c2_headers,
        ).status_code
        == 403
    )

    selected = client.post(
        f"/api/v1/projects/{project_id}/responses/{r1['id']}/select",
        headers=cust_headers,
    )
    assert selected.status_code == 200
    proj_data = selected.json()
    assert proj_data["status"] == "contractor_selected"
    assert proj_data["selectedContractor"]["id"] == registered_contractor["user"]["id"]

    again = client.post(
        f"/api/v1/projects/{project_id}/responses/{r2['id']}/select",
        headers=cust_headers,
    )
    assert again.status_code == 409

    c1_my = client.get("/api/v1/responses/my", headers=c1_headers).json()
    assert c1_my["pagination"]["total"] == 1
    assert c1_my["items"][0]["status"] == "selected"

    c2_my = client.get("/api/v1/responses/my?status=not_selected", headers=c2_headers).json()
    assert c2_my["pagination"]["total"] == 1
    assert c2_my["items"][0]["status"] == "not_selected"


def test_responses_edge_cases_and_not_found(
    client: TestClient,
    fake_db: FakeAsyncSession,
    fake_project_repo: InMemoryProjectRepository,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    contr_headers = auth_headers(registered_contractor["accessToken"])
    project_id = _create_published_project(client, registered_customer["accessToken"])

    empty_list = client.get(f"/api/v1/projects/{project_id}/responses", headers=cust_headers)
    assert empty_list.status_code == 200
    assert empty_list.json()["items"] == []

    unknown_pid = uuid.uuid4()
    assert (
        client.get(f"/api/v1/projects/{unknown_pid}/responses", headers=cust_headers).status_code
        == 404
    )
    assert (
        client.get(
            f"/api/v1/projects/{unknown_pid}/responses/{uuid.uuid4()}",
            headers=cust_headers,
        ).status_code
        == 404
    )
    assert (
        client.post(
            f"/api/v1/projects/{unknown_pid}/responses/{uuid.uuid4()}/select",
            headers=cust_headers,
        ).status_code
        == 404
    )

    assert (
        client.get(
            f"/api/v1/projects/{project_id}/responses/{uuid.uuid4()}",
            headers=cust_headers,
        ).status_code
        == 404
    )
    assert (
        client.post(
            f"/api/v1/projects/{project_id}/responses/{uuid.uuid4()}/select",
            headers=cust_headers,
        ).status_code
        == 404
    )

    other_cust = register_user_via_api(
        client,
        email="other-select@example.com",
        display_name="Другой",
        role="customer",
    )
    r1 = client.post(
        f"/api/v1/projects/{project_id}/responses",
        headers=contr_headers,
        json={"message": "Готов"},
    ).json()
    assert (
        client.post(
            f"/api/v1/projects/{project_id}/responses/{r1['id']}/select",
            headers=auth_headers(other_cust["accessToken"]),
        ).status_code
        == 403
    )

    add_test_user(
        fake_db,
        email="mod-resp@example.com",
        password="StrongPass123",
        role=UserRole.MODERATOR,
    )
    mod_token = client.post(
        "/api/v1/auth/login",
        json={"email": "mod-resp@example.com", "password": "StrongPass123"},
    ).json()["accessToken"]
    assert (
        client.get(
            f"/api/v1/projects/{project_id}/responses/{r1['id']}",
            headers=auth_headers(mod_token),
        ).status_code
        == 200
    )

    assert (
        client.post(
            f"/api/v1/projects/{project_id}/responses/{r1['id']}/select",
            headers=cust_headers,
        ).status_code
        == 200
    )
    fake_project_repo.items[uuid.UUID(project_id)].status = ProjectStatus.PUBLISHED
    assert (
        client.post(
            f"/api/v1/projects/{project_id}/responses/{r1['id']}/select",
            headers=cust_headers,
        ).status_code
        == 409
    )
