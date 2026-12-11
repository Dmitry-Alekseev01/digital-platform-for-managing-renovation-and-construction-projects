import asyncio
import uuid
from datetime import date, datetime, timezone
from decimal import Decimal
from types import SimpleNamespace
from unittest.mock import AsyncMock, MagicMock

from app.api.dependencies import (
    get_master_repository,
    get_plan_repository,
    get_project_repository,
    get_response_repository,
)
from app.models.enums import PlanStatus, ProjectStatus, ResponseStatus, ServicePricingType
from app.models.master import MasterProfile, MasterService
from app.models.plan import WorkPlan, WorkStage
from app.models.project import Project, ProjectResponse
from app.repositories.master_repository import MasterRepository
from app.repositories.plan_repository import PlanRepository
from app.repositories.project_repository import ProjectRepository
from app.repositories.response_repository import ResponseRepository


def _make_result(
    *,
    scalar_one: object = None,
    scalar_one_or_none: object = None,
    scalars_all: list | None = None,
    all_rows: list | None = None,
) -> MagicMock:
    res = MagicMock()
    res.scalar_one.return_value = scalar_one
    res.scalar_one_or_none.return_value = scalar_one_or_none
    res.scalars.return_value.all.return_value = scalars_all or []
    res.all.return_value = all_rows or []
    return res


def _make_mock_db(results: list | None = None) -> MagicMock:
    db = MagicMock()
    db.add = MagicMock()
    db.commit = AsyncMock()
    db.refresh = AsyncMock()
    db.flush = AsyncMock()
    db.delete = AsyncMock()
    if results is not None:
        db.execute = AsyncMock(side_effect=results)
    else:
        db.execute = AsyncMock(return_value=_make_result())
    return db


def test_dependency_factories() -> None:
    db = _make_mock_db()
    assert isinstance(get_project_repository(db), ProjectRepository)
    assert isinstance(get_master_repository(db), MasterRepository)
    assert isinstance(get_response_repository(db), ResponseRepository)
    assert isinstance(get_plan_repository(db), PlanRepository)


def test_project_repository_methods() -> None:
    pid = uuid.uuid4()
    uid = uuid.uuid4()
    mid = uuid.uuid4()
    proj = Project(
        id=pid,
        customer_id=uid,
        title="Кухня",
        description="Описание",
        object_details="Москва",
    )

    async def run() -> None:
        db = _make_mock_db(
            [
                _make_result(scalar_one_or_none=proj),
                _make_result(scalar_one=1),
                _make_result(scalars_all=[proj]),
                _make_result(scalar_one=1),
                _make_result(scalars_all=[proj]),
                _make_result(all_rows=[(pid, 3)]),
                _make_result(scalars_all=[SimpleNamespace(id=uid)]),
                _make_result(scalars_all=[SimpleNamespace(id=mid)]),
            ]
        )
        repo = ProjectRepository(db)
        assert await repo.create(proj) is proj
        assert await repo.save(proj) is proj
        assert await repo.get_by_id(pid) is proj

        items, total = await repo.list_by_participant(
            user_id=uid,
            as_customer=True,
            status_filter=ProjectStatus.DRAFT,
            page=1,
            page_size=10,
        )
        assert total == 1 and items == [proj]

        avail, avail_total = await repo.list_available(search="кухня", page=1, page_size=10)
        assert avail_total == 1 and avail == [proj]

        assert await repo.get_response_counts([]) == {}
        assert await repo.get_response_counts([pid]) == {pid: 3}
        assert await repo.get_users_map([]) == {}
        assert uid in await repo.get_users_map([uid])
        assert await repo.get_media_map([]) == {}
        assert mid in await repo.get_media_map([mid])

    asyncio.run(run())


def test_master_repository_methods() -> None:
    uid = uuid.uuid4()
    sid = uuid.uuid4()
    mid = uuid.uuid4()
    profile = MasterProfile(id=uuid.uuid4(), user_id=uid, city="Москва", about="О себе")
    svc = MasterService(
        id=sid,
        master_id=uid,
        title="Розетка",
        category="Электрика",
        description="Установка",
        pricing_type=ServicePricingType.FIXED,
        price_amount=Decimal("900.00"),
    )
    user = SimpleNamespace(id=uid, display_name="Иван")
    now = datetime.now(timezone.utc).replace(tzinfo=None)
    review_row = (
        SimpleNamespace(rating=5, text="Отлично", created_at=now),
        SimpleNamespace(id=uuid.uuid4(), title="Заказ", completed_at=now),
        SimpleNamespace(display_name="Анна"),
    )

    async def run() -> None:
        db = _make_mock_db(
            [
                _make_result(scalar_one_or_none=profile),
                _make_result(scalar_one_or_none=user),
                _make_result(scalar_one_or_none=mid),
                _make_result(scalar_one_or_none=svc),
                _make_result(scalars_all=[svc]),
                _make_result(scalar_one=1),
                _make_result(scalar_one=1),
                _make_result(all_rows=[(svc, user, profile)]),
                _make_result(all_rows=[(uid, 2, 4.75)]),
                _make_result(all_rows=[review_row]),
            ]
        )
        repo = MasterRepository(db)
        assert await repo.get_profile_by_user_id(uid) is profile
        assert await repo.save_profile(profile) is profile
        assert await repo.get_user_by_id(uid) is user
        assert await repo.media_exists(mid) is True
        assert await repo.create_service(svc) is svc
        assert await repo.save_service(svc) is svc
        await repo.delete_service(svc)
        assert await repo.get_service_by_id(sid) is svc
        assert await repo.list_master_services(uid, include_hidden=False) == [svc]
        assert await repo.count_master_services(uid) == 1

        rows, total = await repo.list_catalog(
            search="розетка",
            category="Электрика",
            city="Москва",
            page=1,
            page_size=10,
        )
        assert total == 1 and len(rows) == 1
        assert await repo.get_review_stats([]) == {}
        assert await repo.get_review_stats([uid]) == {uid: (2, 4.8)}
        completed = await repo.get_completed_works(uid)
        assert len(completed) == 1 and completed[0]["rating"] == 5

    asyncio.run(run())


def test_response_repository_methods() -> None:
    pid = uuid.uuid4()
    uid = uuid.uuid4()
    rid = uuid.uuid4()
    now = datetime.now(timezone.utc).replace(tzinfo=None)
    proj = Project(
        id=pid,
        customer_id=uuid.uuid4(),
        title="Проект",
        description="Описание",
        object_details="Объект",
    )
    resp = ProjectResponse(
        id=rid,
        project_id=pid,
        contractor_id=uid,
        message="Готов",
        status=ResponseStatus.PENDING,
    )

    async def run() -> None:
        db = _make_mock_db(
            [
                _make_result(scalar_one_or_none=resp),
                _make_result(scalar_one_or_none=resp),
                _make_result(scalar_one=1),
                _make_result(scalars_all=[resp]),
                _make_result(scalar_one=1),
                _make_result(scalars_all=[resp]),
                _make_result(),
                _make_result(scalars_all=[SimpleNamespace(id=uid)]),
                _make_result(all_rows=[(uid, 1, 5.0)]),
            ]
        )
        repo = ResponseRepository(db)
        assert await repo.create(resp) is resp
        assert await repo.get_by_id(rid) is resp
        assert await repo.get_by_project_and_contractor(pid, uid) is resp

        items, total = await repo.list_for_project(
            project_id=pid,
            status_filter=ResponseStatus.PENDING,
            page=1,
            page_size=10,
        )
        assert total == 1 and items == [resp]

        my_items, my_total = await repo.list_for_contractor(
            contractor_id=uid,
            status_filter=ResponseStatus.PENDING,
            page=1,
            page_size=10,
        )
        assert my_total == 1 and my_items == [resp]

        updated = await repo.select_contractor(
            project=proj,
            selected_response=resp,
            updated_at=now,
        )
        assert updated.contractor_id == uid
        assert await repo.get_users_map([]) == {}
        assert uid in await repo.get_users_map([uid])
        assert await repo.get_review_stats([]) == {}
        assert await repo.get_review_stats([uid]) == {uid: (1, 5.0)}

    asyncio.run(run())


def test_plan_repository_methods() -> None:
    pid = uuid.uuid4()
    plan_id = uuid.uuid4()
    stage_id = uuid.uuid4()
    now = datetime.now(timezone.utc).replace(tzinfo=None)
    proj = Project(
        id=pid,
        customer_id=uuid.uuid4(),
        title="Проект",
        description="Описание",
        object_details="Объект",
    )
    plan = WorkPlan(
        id=plan_id,
        project_id=pid,
        version=1,
        works_description="Работы",
        planned_start_date=date(2026, 12, 15),
        planned_end_date=date(2026, 12, 20),
        estimated_cost_amount=Decimal("5000.00"),
        estimated_cost_currency="RUB",
        status=PlanStatus.DRAFT,
    )
    stage = WorkStage(
        id=stage_id,
        plan_id=plan_id,
        title="Этап 1",
        description="Описание",
        planned_start_date=date(2026, 12, 15),
        planned_end_date=date(2026, 12, 20),
        estimated_cost_amount=Decimal("5000.00"),
        estimated_cost_currency="RUB",
    )

    async def run() -> None:
        db = _make_mock_db(
            [
                _make_result(scalars_all=[plan]),
                _make_result(scalar_one_or_none=plan),
                _make_result(scalar_one=2),
                _make_result(),
                _make_result(scalar_one_or_none=plan),
                _make_result(),
                _make_result(scalar_one_or_none=plan),
                _make_result(scalar_one_or_none=plan),
                _make_result(scalar_one_or_none=plan),
                _make_result(all_rows=[(stage_id, 2)]),
            ]
        )
        repo = PlanRepository(db)
        assert await repo.list_by_project(pid) == [plan]
        assert await repo.get_by_id(plan_id) is plan
        assert await repo.get_max_version(pid) == 2
        assert (
            await repo.create_plan(
                plan=plan,
                stages=[stage],
                supersede_revision_requested=True,
            )
            is plan
        )
        assert await repo.replace_draft_plan(plan=plan, new_stages=[stage]) is plan
        assert await repo.submit_plan(plan=plan, project=proj, now=now) is plan
        assert (
            await repo.decide_plan(
                plan=plan,
                project=proj,
                new_plan_status=PlanStatus.APPROVED,
                new_project_status=ProjectStatus.IN_PROGRESS,
                comment=None,
                now=now,
            )
            is plan
        )
        assert await repo.get_stage_report_counts([]) == {}
        assert await repo.get_stage_report_counts([stage_id]) == {stage_id: 2}

    asyncio.run(run())
