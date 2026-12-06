import uuid
from types import SimpleNamespace

from fastapi.testclient import TestClient

from app.models.enums import ProjectStatus, UserRole
from tests.conftest import (
    FakeAsyncSession,
    InMemoryProjectRepository,
    add_test_user,
    auth_headers,
    register_user_via_api,
)


def test_create_project_draft_and_permissions(
    client: TestClient,
    fake_project_repo: InMemoryProjectRepository,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    photo_id = uuid.uuid4()
    fake_project_repo.media_items[photo_id] = SimpleNamespace(
        id=photo_id,
        url=f"/api/v1/media/{photo_id}",
    )

    # Contractor cannot create project
    forbidden = client.post(
        "/api/v1/projects",
        headers=auth_headers(registered_contractor["accessToken"]),
        json={
            "title": "Ремонт кухни",
            "description": "Покраска стен и укладка плитки",
            "objectDetails": "Квартира 45 кв.м",
        },
    )
    assert forbidden.status_code == 403

    # Unknown photoMediaId -> 404
    missing_photo = client.post(
        "/api/v1/projects",
        headers=auth_headers(registered_customer["accessToken"]),
        json={
            "title": "Ремонт кухни",
            "description": "Покраска стен",
            "objectDetails": "Квартира 45 кв.м",
            "photoMediaIds": [str(uuid.uuid4())],
        },
    )
    assert missing_photo.status_code == 404

    # Validation error for short title -> 422
    short_title = client.post(
        "/api/v1/projects",
        headers=auth_headers(registered_customer["accessToken"]),
        json={
            "title": "АБ",
            "description": "Покраска стен",
            "objectDetails": "Квартира",
        },
    )
    assert short_title.status_code == 422

    # Successful creation with deduplicated photo IDs
    created = client.post(
        "/api/v1/projects",
        headers=auth_headers(registered_customer["accessToken"]),
        json={
            "title": "Ремонт кухни",
            "description": "Покраска стен и укладка плитки",
            "objectDetails": "Квартира 45 кв.м",
            "photoMediaIds": [str(photo_id), str(photo_id)],
        },
    )
    assert created.status_code == 201
    data = created.json()
    assert data["status"] == "draft"
    assert data["title"] == "Ремонт кухни"
    assert data["customer"]["id"] == registered_customer["user"]["id"]
    assert data["selectedContractor"] is None
    assert len(data["photos"]) == 1
    assert data["photos"][0]["mediaId"] == str(photo_id)
    assert data["responseCount"] == 0
    assert data["publishedAt"] is None


def test_update_and_publish_project_flow(
    client: TestClient,
    registered_customer: dict,
) -> None:
    headers = auth_headers(registered_customer["accessToken"])
    other_customer = register_user_via_api(
        client,
        email="other-cust@example.com",
        display_name="Другой Заказчик",
        role="customer",
    )
    other_headers = auth_headers(other_customer["accessToken"])

    create_resp = client.post(
        "/api/v1/projects",
        headers=headers,
        json={
            "title": "Черновой ремонт",
            "description": "Штукатурка",
            "objectDetails": "Студия 30 кв.м",
        },
    )
    project_id = create_resp.json()["id"]

    # Another customer cannot edit or publish
    other_edit = client.patch(
        f"/api/v1/projects/{project_id}",
        headers=other_headers,
        json={"title": "Взлом"},
    )
    assert other_edit.status_code == 403

    other_pub = client.post(
        f"/api/v1/projects/{project_id}/publish",
        headers=other_headers,
    )
    assert other_pub.status_code == 403

    # Empty patch -> 422
    empty_patch = client.patch(
        f"/api/v1/projects/{project_id}",
        headers=headers,
        json={},
    )
    assert empty_patch.status_code == 422

    # Valid patch in draft
    updated = client.patch(
        f"/api/v1/projects/{project_id}",
        headers=headers,
        json={"title": "Капитальный ремонт студии"},
    )
    assert updated.status_code == 200
    assert updated.json()["title"] == "Капитальный ремонт студии"

    # Publish project
    published = client.post(f"/api/v1/projects/{project_id}/publish", headers=headers)
    assert published.status_code == 200
    assert published.json()["status"] == "published"
    assert published.json()["publishedAt"] is not None

    # Cannot edit or re-publish after publication
    late_edit = client.patch(
        f"/api/v1/projects/{project_id}",
        headers=headers,
        json={"title": "Поздняя правка"},
    )
    assert late_edit.status_code == 409

    re_publish = client.post(f"/api/v1/projects/{project_id}/publish", headers=headers)
    assert re_publish.status_code == 409


def test_list_my_projects_and_available_projects(
    client: TestClient,
    fake_project_repo: InMemoryProjectRepository,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    contr_headers = auth_headers(registered_contractor["accessToken"])

    p1 = client.post(
        "/api/v1/projects",
        headers=cust_headers,
        json={
            "title": "Ванная комната",
            "description": "Плитка и сантехника",
            "objectDetails": "Санузел 6 кв.м",
        },
    ).json()
    p2 = client.post(
        "/api/v1/projects",
        headers=cust_headers,
        json={
            "title": "Балкон",
            "description": "Утепление и остекление",
            "objectDetails": "Балкон 4 кв.м",
        },
    ).json()
    client.post(f"/api/v1/projects/{p1['id']}/publish", headers=cust_headers)

    # Customer cannot call /available
    assert client.get("/api/v1/projects/available", headers=cust_headers).status_code == 403

    # Contractor sees only published in /available, search works
    avail = client.get("/api/v1/projects/available", headers=contr_headers)
    assert avail.status_code == 200
    assert avail.json()["pagination"]["total"] == 1
    assert avail.json()["items"][0]["id"] == p1["id"]

    search_miss = client.get(
        "/api/v1/projects/available?search=балкон",
        headers=contr_headers,
    )
    assert search_miss.status_code == 200
    assert search_miss.json()["pagination"]["total"] == 0

    search_hit = client.get(
        "/api/v1/projects/available?search=плитка",
        headers=contr_headers,
    )
    assert search_hit.status_code == 200
    assert search_hit.json()["pagination"]["total"] == 1

    # Customer lists own projects with pagination and status filter
    my_all = client.get("/api/v1/projects?page=1&pageSize=1", headers=cust_headers)
    assert my_all.status_code == 200
    assert my_all.json()["pagination"]["total"] == 2
    assert my_all.json()["pagination"]["totalPages"] == 2
    assert len(my_all.json()["items"]) == 1

    my_draft = client.get("/api/v1/projects?status=draft", headers=cust_headers)
    assert my_draft.status_code == 200
    assert my_draft.json()["pagination"]["total"] == 1
    assert my_draft.json()["items"][0]["id"] == p2["id"]

    # Contractor initially has 0 assigned projects, then gets p1 assigned
    empty_assigned = client.get("/api/v1/projects", headers=contr_headers)
    assert empty_assigned.json()["pagination"]["total"] == 0

    p1_obj = fake_project_repo.items[uuid.UUID(p1["id"])]
    p1_obj.contractor_id = uuid.UUID(registered_contractor["user"]["id"])
    p1_obj.status = ProjectStatus.IN_PROGRESS

    assigned = client.get("/api/v1/projects", headers=contr_headers)
    assert assigned.status_code == 200
    assert assigned.json()["pagination"]["total"] == 1
    contractor_id = assigned.json()["items"][0]["selectedContractor"]["id"]
    assert contractor_id == registered_contractor["user"]["id"]


def test_get_project_access_control(
    client: TestClient,
    fake_db: FakeAsyncSession,
    fake_project_repo: InMemoryProjectRepository,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    contr_headers = auth_headers(registered_contractor["accessToken"])
    other_customer = register_user_via_api(
        client,
        email="stranger@example.com",
        display_name="Чужой Заказчик",
        role="customer",
    )

    draft_id = client.post(
        "/api/v1/projects",
        headers=cust_headers,
        json={
            "title": "Скрытый черновик",
            "description": "Описание",
            "objectDetails": "Объект",
        },
    ).json()["id"]

    assert client.get(f"/api/v1/projects/{uuid.uuid4()}", headers=cust_headers).status_code == 404
    assert client.get(f"/api/v1/projects/{draft_id}", headers=cust_headers).status_code == 200
    assert client.get(f"/api/v1/projects/{draft_id}", headers=contr_headers).status_code == 403

    other_get = client.get(
        f"/api/v1/projects/{draft_id}",
        headers=auth_headers(other_customer["accessToken"]),
    )
    assert other_get.status_code == 403

    # Once published, contractor can view it; once hidden, contractor loses access
    client.post(f"/api/v1/projects/{draft_id}/publish", headers=cust_headers)
    assert client.get(f"/api/v1/projects/{draft_id}", headers=contr_headers).status_code == 200

    fake_project_repo.items[uuid.UUID(draft_id)].status = ProjectStatus.HIDDEN
    assert client.get(f"/api/v1/projects/{draft_id}", headers=contr_headers).status_code == 403

    # Moderator can inspect hidden project
    mod = add_test_user(
        fake_db,
        email="mod@example.com",
        password="StrongPass123",
        role=UserRole.MODERATOR,
    )
    _ = mod
    mod_login = client.post(
        "/api/v1/auth/login",
        json={"email": "mod@example.com", "password": "StrongPass123"},
    )
    mod_headers = auth_headers(mod_login.json()["accessToken"])
    assert client.get(f"/api/v1/projects/{draft_id}", headers=mod_headers).status_code == 200
