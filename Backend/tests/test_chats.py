import uuid

from fastapi.testclient import TestClient

from app.models.enums import ProjectStatus
from tests.conftest import InMemoryProjectRepository, auth_headers, register_user_via_api


def test_chats_folders_unread_and_archive_on_select(
    client: TestClient,
    fake_project_repo: InMemoryProjectRepository,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    c1_id = registered_contractor["user"]["id"]
    c1_headers = auth_headers(registered_contractor["accessToken"])

    c2 = register_user_via_api(
        client,
        email="chat-c2@example.com",
        display_name="Анна Соколова",
        role="contractor",
    )
    c2_id = c2["user"]["id"]
    c2_headers = auth_headers(c2["accessToken"])

    init_chats = client.get("/api/v1/chats", headers=cust_headers)
    assert init_chats.status_code == 200
    assert init_chats.json()["items"] == []

    proj = client.post(
        "/api/v1/projects",
        headers=cust_headers,
        json={
            "title": "Перенести розетки",
            "description": "4 точки на кухне",
            "objectDetails": "Москва",
        },
    ).json()
    pid = proj["id"]
    client.post(f"/api/v1/projects/{pid}/publish", headers=cust_headers)

    r1 = client.post(
        f"/api/v1/projects/{pid}/responses",
        headers=c1_headers,
        json={"message": "Могу в четверг"},
    ).json()
    client.post(
        f"/api/v1/projects/{pid}/responses",
        headers=c2_headers,
        json={"message": "Могу в среду"},
    )

    assert (
        client.post(
            f"/api/v1/chats/{pid}/{c2_id}/messages",
            headers=cust_headers,
            json={"body": "   "},
        ).status_code
        == 422
    )
    sent = client.post(
        f"/api/v1/chats/{pid}/{c2_id}/messages",
        headers=cust_headers,
        json={"body": "Сможете начать до обеда?"},
    )
    assert sent.status_code == 201
    assert sent.json()["isMine"] is True

    c2_chats = client.get("/api/v1/chats?folder=offers", headers=c2_headers).json()
    assert len(c2_chats["items"]) == 1
    assert c2_chats["unreadByFolder"]["offers"] == 1
    assert c2_chats["items"][0]["unreadCount"] == 1

    peek = client.get(
        f"/api/v1/chats/{pid}/{c2_id}/messages?markAsRead=false",
        headers=c2_headers,
    ).json()
    assert len(peek["items"]) == 1
    assert peek["items"][0]["isMine"] is False
    assert peek["thread"]["unreadCount"] == 1

    marked = client.post(f"/api/v1/chats/{pid}/{c2_id}/read", headers=c2_headers)
    assert marked.status_code == 200
    assert marked.json()["markedCount"] == 1

    client.post(
        f"/api/v1/chats/{pid}/{c2_id}/messages",
        headers=c2_headers,
        json={"body": "Да, приеду к 10:00"},
    )
    cust_thread = client.get(f"/api/v1/chats/{pid}/{c2_id}/messages", headers=cust_headers)
    assert cust_thread.status_code == 200
    assert cust_thread.json()["thread"]["unreadCount"] == 0
    assert len(cust_thread.json()["items"]) == 2

    client.post(
        f"/api/v1/projects/{pid}/responses/{r1['id']}/select",
        headers=cust_headers,
    )

    cust_work = client.get("/api/v1/chats?folder=work", headers=cust_headers).json()
    assert len(cust_work["items"]) == 1
    assert cust_work["items"][0]["contractorId"] == c1_id
    assert cust_work["items"][0]["canSendMessage"] is True

    cust_arch = client.get("/api/v1/chats?folder=archive", headers=cust_headers).json()
    assert len(cust_arch["items"]) == 1
    assert cust_arch["items"][0]["contractorId"] == c2_id
    assert cust_arch["items"][0]["canSendMessage"] is False

    archived_send = client.post(
        f"/api/v1/chats/{pid}/{c2_id}/messages",
        headers=c2_headers,
        json={"body": "Подождите, я ещё могу!"},
    )
    assert archived_send.status_code == 409

    fake_project_repo.items[uuid.UUID(pid)].status = ProjectStatus.COMPLETED
    assert (
        client.post(
            f"/api/v1/chats/{pid}/{c1_id}/messages",
            headers=c1_headers,
            json={"body": "После завершения"},
        ).status_code
        == 409
    )


def test_chats_access_control_and_not_found(
    client: TestClient,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    c1_id = registered_contractor["user"]["id"]
    c1_headers = auth_headers(registered_contractor["accessToken"])

    stranger = register_user_via_api(
        client,
        email="stranger-chat@example.com",
        display_name="Чужой",
        role="contractor",
    )

    proj = client.post(
        "/api/v1/projects",
        headers=cust_headers,
        json={
            "title": "Покраска",
            "description": "Стены",
            "objectDetails": "Москва",
        },
    ).json()
    pid = proj["id"]

    assert (
        client.get(
            f"/api/v1/chats/{uuid.uuid4()}/{c1_id}/messages",
            headers=cust_headers,
        ).status_code
        == 404
    )

    assert (
        client.get(
            f"/api/v1/chats/{pid}/{c1_id}/messages",
            headers=c1_headers,
        ).status_code
        == 404
    )

    assert (
        client.get(
            f"/api/v1/chats/{pid}/{c1_id}/messages",
            headers=auth_headers(stranger["accessToken"]),
        ).status_code
        == 403
    )
