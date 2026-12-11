import uuid

from fastapi.testclient import TestClient

from tests.conftest import auth_headers, register_user_via_api


def _setup_project_with_selected_contractor(
    client: TestClient,
    cust_token: str,
    contr_token: str,
) -> str:
    c_headers = auth_headers(cust_token)
    m_headers = auth_headers(contr_token)
    proj = client.post(
        "/api/v1/projects",
        headers=c_headers,
        json={
            "title": "Покрасить стены на кухне",
            "description": "Два слоя краски, 18 кв.м",
            "objectDetails": "Москва, кухня",
        },
    ).json()
    client.post(f"/api/v1/projects/{proj['id']}/publish", headers=c_headers)
    resp = client.post(
        f"/api/v1/projects/{proj['id']}/responses",
        headers=m_headers,
        json={"message": "Готова покрасить"},
    ).json()
    selected = client.post(
        f"/api/v1/projects/{proj['id']}/responses/{resp['id']}/select",
        headers=c_headers,
    )
    assert selected.status_code == 200
    return proj["id"]


def _sample_plan_payload(amount: int = 9000) -> dict:
    return {
        "worksDescription": "Подготовка стен и покраска в 2 слоя",
        "plannedStartDate": "2026-12-15",
        "plannedEndDate": "2026-12-18",
        "estimatedCost": {"amount": amount, "currency": "RUB"},
        "stages": [
            {
                "title": "Грунтовка",
                "description": "Грунтование поверхности",
                "plannedStartDate": "2026-12-15",
                "plannedEndDate": "2026-12-16",
                "estimatedCost": {"amount": 3000, "currency": "RUB"},
            },
            {
                "title": "Покраска",
                "description": "Покраска в два слоя",
                "plannedStartDate": "2026-12-17",
                "plannedEndDate": "2026-12-18",
                "estimatedCost": {"amount": amount - 3000, "currency": "RUB"},
            },
        ],
    }


def test_plan_validation_and_permissions(
    client: TestClient,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    contr_headers = auth_headers(registered_contractor["accessToken"])
    other_contr = register_user_via_api(
        client,
        email="other-contr@example.com",
        display_name="Чужой Мастер",
        role="contractor",
    )
    other_headers = auth_headers(other_contr["accessToken"])

    project_id = _setup_project_with_selected_contractor(
        client,
        registered_customer["accessToken"],
        registered_contractor["accessToken"],
    )

    assert (
        client.post(
            f"/api/v1/projects/{project_id}/plans",
            headers=cust_headers,
            json=_sample_plan_payload(),
        ).status_code
        == 403
    )
    assert (
        client.post(
            f"/api/v1/projects/{project_id}/plans",
            headers=other_headers,
            json=_sample_plan_payload(),
        ).status_code
        == 403
    )

    assert (
        client.get(
            f"/api/v1/projects/{project_id}/plans",
            headers=other_headers,
        ).status_code
        == 403
    )

    bad_dates = _sample_plan_payload()
    bad_dates["plannedEndDate"] = "2026-12-10"
    assert (
        client.post(
            f"/api/v1/projects/{project_id}/plans",
            headers=contr_headers,
            json=bad_dates,
        ).status_code
        == 422
    )

    no_stages = _sample_plan_payload()
    no_stages["stages"] = []
    assert (
        client.post(
            f"/api/v1/projects/{project_id}/plans",
            headers=contr_headers,
            json=no_stages,
        ).status_code
        == 422
    )


def test_plan_draft_revision_and_approval_flow(
    client: TestClient,
    registered_customer: dict,
    registered_contractor: dict,
) -> None:
    cust_headers = auth_headers(registered_customer["accessToken"])
    contr_headers = auth_headers(registered_contractor["accessToken"])

    project_id = _setup_project_with_selected_contractor(
        client,
        registered_customer["accessToken"],
        registered_contractor["accessToken"],
    )

    v1_resp = client.post(
        f"/api/v1/projects/{project_id}/plans",
        headers=contr_headers,
        json=_sample_plan_payload(amount=10000),
    )
    assert v1_resp.status_code == 201
    v1 = v1_resp.json()
    assert v1["version"] == 1
    assert v1["status"] == "draft"
    assert len(v1["stages"]) == 2

    assert (
        client.post(
            f"/api/v1/projects/{project_id}/plans",
            headers=contr_headers,
            json=_sample_plan_payload(amount=9000),
        ).status_code
        == 409
    )

    updated = client.put(
        f"/api/v1/projects/{project_id}/plans/{v1['id']}",
        headers=contr_headers,
        json=_sample_plan_payload(amount=9000),
    )
    assert updated.status_code == 200
    assert float(updated.json()["estimatedCost"]["amount"]) == 9000

    submitted = client.post(
        f"/api/v1/projects/{project_id}/plans/{v1['id']}/submit",
        headers=contr_headers,
    )
    assert submitted.status_code == 200
    assert submitted.json()["status"] == "submitted"
    assert submitted.json()["submittedAt"] is not None

    proj_after_submit = client.get(f"/api/v1/projects/{project_id}", headers=cust_headers).json()
    assert proj_after_submit["status"] == "plan_approval"

    assert (
        client.put(
            f"/api/v1/projects/{project_id}/plans/{v1['id']}",
            headers=contr_headers,
            json=_sample_plan_payload(amount=8000),
        ).status_code
        == 409
    )

    no_comment = client.post(
        f"/api/v1/projects/{project_id}/plans/{v1['id']}/decision",
        headers=cust_headers,
        json={"decision": "request_revision"},
    )
    assert no_comment.status_code == 422

    rev_resp = client.post(
        f"/api/v1/projects/{project_id}/plans/{v1['id']}/decision",
        headers=cust_headers,
        json={"decision": "request_revision", "comment": "Снизьте стоимость до 8500"},
    )
    assert rev_resp.status_code == 200
    assert rev_resp.json()["status"] == "revision_requested"
    assert rev_resp.json()["decisionComment"] == "Снизьте стоимость до 8500"

    v2 = client.post(
        f"/api/v1/projects/{project_id}/plans",
        headers=contr_headers,
        json=_sample_plan_payload(amount=8500),
    ).json()
    assert v2["version"] == 2

    v1_checked = client.get(
        f"/api/v1/projects/{project_id}/plans/{v1['id']}",
        headers=contr_headers,
    ).json()
    assert v1_checked["status"] == "superseded"

    client.post(f"/api/v1/projects/{project_id}/plans/{v2['id']}/submit", headers=contr_headers)
    approved = client.post(
        f"/api/v1/projects/{project_id}/plans/{v2['id']}/decision",
        headers=cust_headers,
        json={"decision": "approve"},
    )
    assert approved.status_code == 200
    assert approved.json()["status"] == "approved"

    proj_final = client.get(f"/api/v1/projects/{project_id}", headers=cust_headers).json()
    assert proj_final["status"] == "in_progress"

    all_plans = client.get(f"/api/v1/projects/{project_id}/plans", headers=cust_headers).json()
    assert [p["version"] for p in all_plans["items"]] == [1, 2]
    assert (
        client.get(
            f"/api/v1/projects/{project_id}/plans/{uuid.uuid4()}", headers=cust_headers
        ).status_code
        == 404
    )
