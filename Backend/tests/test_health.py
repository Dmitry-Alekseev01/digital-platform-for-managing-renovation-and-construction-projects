from fastapi.testclient import TestClient

from tests.conftest import FakeAsyncSession


def test_health_live(client: TestClient) -> None:
    response = client.get("/health/live")
    assert response.status_code == 200
    assert response.json() == {"status": "ok"}


def test_health_ready_ok(client: TestClient) -> None:
    response = client.get("/health/ready")
    assert response.status_code == 200
    assert response.json() == {"status": "ready"}


def test_health_ready_db_unavailable(
    client: TestClient,
    fake_db: FakeAsyncSession,
) -> None:
    fake_db.fail_health_check = True
    response = client.get("/health/ready")
    assert response.status_code == 503
    assert response.json() == {"status": "unavailable"}
