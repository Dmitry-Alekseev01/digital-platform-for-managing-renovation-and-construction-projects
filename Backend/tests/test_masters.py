import uuid
from datetime import datetime, timezone

from fastapi.testclient import TestClient

from app.models.enums import UserRole
from tests.conftest import FakeAsyncSession, InMemoryMasterRepository, add_test_user, auth_headers


def test_master_onboarding_and_become_master_from_customer(
    client: TestClient,
    fake_db: FakeAsyncSession,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    contr_headers = auth_headers(registered_contractor["accessToken"])
    cust_headers = auth_headers(registered_customer["accessToken"])

    # Profile not yet created -> 404
    assert client.get("/api/v1/masters/me/profile", headers=contr_headers).status_code == 404

    # Cannot create service before filling master profile -> 409
    no_profile_svc = client.post(
        "/api/v1/masters/me/services",
        headers=contr_headers,
        json={
            "title": "Замена розетки",
            "category": "Электрика",
            "description": "Установка новой розетки",
            "pricing": "fixed",
            "price": 900,
            "unit": "за штуку",
        },
    )
    assert no_profile_svc.status_code == 409

    # Moderator cannot become a master -> 403
    add_test_user(
        fake_db,
        email="mod-master@example.com",
        password="StrongPass123",
        role=UserRole.MODERATOR,
    )
    mod_token = client.post(
        "/api/v1/auth/login",
        json={"email": "mod-master@example.com", "password": "StrongPass123"},
    ).json()["accessToken"]
    mod_attempt = client.put(
        "/api/v1/masters/me/profile",
        headers=auth_headers(mod_token),
        json={"displayName": "Мод", "city": "Москва", "about": ""},
    )
    assert mod_attempt.status_code == 403

    # Customer clicks "Become a master" -> role upgrades to contractor
    become = client.put(
        "/api/v1/masters/me/profile",
        headers=cust_headers,
        json={
            "displayName": "Иван Петров",
            "city": "Москва",
            "about": "Занимаюсь электрикой в квартирах",
        },
    )
    assert become.status_code == 200
    data = become.json()
    assert data["displayName"] == "Иван Петров"
    assert data["city"] == "Москва"
    assert data["servicesCount"] == 0

    me_after = client.get("/api/v1/users/me", headers=cust_headers).json()
    assert me_after["role"] == "contractor"


def test_master_services_crud_pricing_and_visibility(
    client: TestClient,
    registered_contractor: dict,
    registered_customer: dict,
) -> None:
    headers = auth_headers(registered_contractor["accessToken"])
    other_headers = auth_headers(registered_customer["accessToken"])

    client.put(
        "/api/v1/masters/me/profile",
        headers=headers,
        json={"displayName": "Иван Петров", "city": "Москва", "about": "Электрик"},
    )

    # fixed without price -> 422
    bad_fixed = client.post(
        "/api/v1/masters/me/services",
        headers=headers,
        json={
            "title": "Замена розетки",
            "category": "Электрика",
            "description": "Описание",
            "pricing": "fixed",
            "unit": "за штуку",
        },
    )
    assert bad_fixed.status_code == 422

    # Create fixed service ("Замена розетки")
    s1 = client.post(
        "/api/v1/masters/me/services",
        headers=headers,
        json={
            "title": "Замена розетки",
            "category": "Электрика",
            "description": "Сниму старую, поставлю новую.",
            "pricing": "fixed",
            "price": 900,
            "unit": "за штуку",
            "sampleCaption": "Заменил две розетки на кухне.",
        },
    )
    assert s1.status_code == 201
    s1_data = s1.json()
    assert s1_data["price"] == "900.00" or float(s1_data["price"]) == 900
    assert s1_data["isHidden"] is False

    # Create "agree" service ("Замена выключателя")
    s2 = client.post(
        "/api/v1/masters/me/services",
        headers=headers,
        json={
            "title": "Замена выключателя",
            "category": "Электрика",
            "description": "Замена одноклавишного выключателя.",
            "pricing": "agree",
            "price": 500,
            "unit": "за штуку",
        },
    )
    assert s2.status_code == 201
    assert s2.json()["price"] is None

    # Own list has both services
    own_list = client.get("/api/v1/masters/me/services", headers=headers)
    assert own_list.status_code == 200
    assert len(own_list.json()) == 2

    # Customer cannot access master-only service endpoints -> 403
    assert client.get("/api/v1/masters/me/services", headers=other_headers).status_code == 403

    # Edit service -> switch pricing from agree to fixed without price -> 422
    s2_id = s2.json()["id"]
    bad_patch = client.patch(
        f"/api/v1/masters/me/services/{s2_id}",
        headers=headers,
        json={"pricing": "fixed"},
    )
    assert bad_patch.status_code == 422

    # Valid edit
    good_patch = client.patch(
        f"/api/v1/masters/me/services/{s2_id}",
        headers=headers,
        json={"pricing": "from", "price": 750},
    )
    assert good_patch.status_code == 200
    assert good_patch.json()["pricing"] == "from"

    # Hide service from catalog, verify own list still shows it, public catalog hides it
    s1_id = s1_data["id"]
    hidden = client.patch(
        f"/api/v1/masters/me/services/{s1_id}/visibility",
        headers=headers,
        json={"isHidden": True},
    )
    assert hidden.status_code == 200
    assert hidden.json()["isHidden"] is True

    assert client.get(f"/api/v1/services/{s1_id}").status_code == 404
    assert client.get(f"/api/v1/masters/me/services/{s1_id}", headers=headers).status_code == 200

    # Show again and delete s2
    shown = client.patch(
        f"/api/v1/masters/me/services/{s1_id}/visibility",
        headers=headers,
        json={"isHidden": False},
    )
    assert shown.json()["isHidden"] is False
    assert client.delete(f"/api/v1/masters/me/services/{s2_id}", headers=headers).status_code == 204
    assert len(client.get("/api/v1/masters/me/services", headers=headers).json()) == 1


def test_public_catalog_search_and_master_page(
    client: TestClient,
    fake_master_repo: InMemoryMasterRepository,
    registered_contractor: dict,
) -> None:
    headers = auth_headers(registered_contractor["accessToken"])
    master_id = uuid.UUID(registered_contractor["user"]["id"])

    client.put(
        "/api/v1/masters/me/profile",
        headers=headers,
        json={
            "displayName": "Иван Петров",
            "city": "Москва",
            "about": "Электрика в квартирах",
        },
    )
    s1 = client.post(
        "/api/v1/masters/me/services",
        headers=headers,
        json={
            "title": "Замена розетки",
            "category": "Электрика",
            "description": "Поставлю новую розетку.",
            "pricing": "fixed",
            "price": 900,
            "unit": "за штуку",
            "sampleCaption": "Кухня: заменил 2 розетки.",
        },
    ).json()
    s2 = client.post(
        "/api/v1/masters/me/services",
        headers=headers,
        json={
            "title": "Замена смесителя",
            "category": "Сантехника",
            "description": "Подключение смесителя.",
            "pricing": "fixed",
            "price": 1800,
            "unit": "за работу",
        },
    ).json()
    # Hide s2 to verify it is excluded from public catalog and public profile
    client.patch(
        f"/api/v1/masters/me/services/{s2['id']}/visibility",
        headers=headers,
        json={"isHidden": True},
    )

    # Categories endpoint works for guest without auth
    cats = client.get("/api/v1/services/categories")
    assert cats.status_code == 200
    assert "Электрика" in cats.json()

    # Search by query ("розетки") and by non-existent query ("паркеты")
    hit = client.get("/api/v1/services?search=розетки")
    assert hit.status_code == 200
    assert hit.json()["pagination"]["total"] == 1
    assert hit.json()["items"][0]["id"] == s1["id"]
    assert hit.json()["items"][0]["master"]["city"] == "Москва"

    miss = client.get("/api/v1/services?search=паркеты")
    assert miss.status_code == 200
    assert miss.json()["pagination"]["total"] == 0

    by_cat = client.get("/api/v1/services?category=Электрика&city=Москва")
    assert by_cat.status_code == 200
    assert by_cat.json()["pagination"]["total"] == 1

    # Public service detail works for guest
    detail = client.get(f"/api/v1/services/{s1['id']}")
    assert detail.status_code == 200
    assert detail.json()["title"] == "Замена розетки"

    # Public master page includes services, work samples, and completed works
    fake_master_repo.review_stats[master_id] = (1, 5.0)
    fake_master_repo.completed_works[master_id] = [
        {
            "project_id": uuid.uuid4(),
            "title": "Замена двух розеток на кухне",
            "client_name": "Елена К.",
            "rating": 5,
            "comment": "Фартук остался целым.",
            "completed_at": datetime.now(timezone.utc).replace(tzinfo=None),
        }
    ]
    pub = client.get(f"/api/v1/masters/{master_id}")
    assert pub.status_code == 200
    pub_data = pub.json()
    assert pub_data["displayName"] == "Иван Петров"
    assert pub_data["reviewCount"] == 1
    assert pub_data["averageRating"] == 5.0
    assert len(pub_data["services"]) == 1
    assert len(pub_data["workSamples"]) == 1
    assert pub_data["workSamples"][0]["caption"] == "Кухня: заменил 2 розетки."
    assert len(pub_data["completedWorks"]) == 1

    assert client.get(f"/api/v1/masters/{uuid.uuid4()}").status_code == 404
