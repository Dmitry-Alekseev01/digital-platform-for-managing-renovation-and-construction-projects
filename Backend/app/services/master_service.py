import math
from datetime import datetime, timezone
from typing import List, Optional, Tuple
from uuid import UUID

from app.core.exceptions import AppException, ConflictError, ForbiddenError, NotFoundError
from app.models.enums import ServicePricingType, UserRole, UserStatus
from app.models.master import MasterProfile, MasterService
from app.models.user import User
from app.repositories.master_repository import MasterRepository
from app.schemas.common import Pagination
from app.schemas.master import (
    CompletedWorkOut,
    MasterProfileOut,
    MasterProfileUpsertRequest,
    MasterPublicOut,
    MasterShortOut,
    ServiceCatalogItem,
    ServiceCatalogPage,
    ServiceCreateRequest,
    ServiceOut,
    ServiceUpdateRequest,
    WorkSampleOut,
)


def _utcnow_naive() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


def _service_to_out(svc: MasterService) -> ServiceOut:
    return ServiceOut(
        id=svc.id,
        master_id=svc.master_id,
        title=svc.title,
        category=svc.category,
        description=svc.description,
        pricing=svc.pricing_type,
        price=svc.price_amount,
        currency=svc.price_currency,
        unit=svc.unit,
        sample_caption=svc.sample_caption,
        sample_photo_media_id=svc.sample_photo_media_id,
        is_hidden=svc.is_hidden,
        created_at=svc.created_at,
        updated_at=svc.updated_at,
    )


def _build_master_short(
    user: User,
    profile: MasterProfile,
    stats: Tuple[int, Optional[float]],
) -> MasterShortOut:
    review_count, average_rating = stats
    return MasterShortOut(
        id=user.id,
        display_name=user.display_name,
        city=profile.city,
        review_count=review_count,
        average_rating=average_rating,
    )


async def upsert_my_profile(
    repo: MasterRepository,
    *,
    current_user: User,
    payload: MasterProfileUpsertRequest,
) -> MasterProfileOut:
    if current_user.role not in (UserRole.CUSTOMER, UserRole.CONTRACTOR):
        raise ForbiddenError("Профиль мастера доступен только заказчикам и исполнителям")

    now = _utcnow_naive()
    current_user.display_name = payload.display_name.strip()
    if current_user.role == UserRole.CUSTOMER:
        current_user.role = UserRole.CONTRACTOR

    profile = await repo.get_profile_by_user_id(current_user.id)
    if profile is None:
        profile = MasterProfile(
            user_id=current_user.id,
            city=payload.city.strip(),
            about=payload.about.strip(),
            created_at=now,
            updated_at=now,
        )
    else:
        profile.city = payload.city.strip()
        profile.about = payload.about.strip()
        profile.updated_at = now

    saved = await repo.save_profile(profile)
    services_count = await repo.count_master_services(current_user.id)
    stats_map = await repo.get_review_stats([current_user.id])
    review_count, avg_rating = stats_map.get(current_user.id, (0, None))

    return MasterProfileOut(
        id=current_user.id,
        display_name=current_user.display_name,
        city=saved.city,
        about=saved.about,
        review_count=review_count,
        average_rating=avg_rating,
        services_count=services_count,
        created_at=saved.created_at,
        updated_at=saved.updated_at,
    )


async def get_my_profile(
    repo: MasterRepository,
    *,
    current_user: User,
) -> MasterProfileOut:
    profile = await repo.get_profile_by_user_id(current_user.id)
    if profile is None:
        raise NotFoundError("Профиль мастера ещё не оформлен")

    services_count = await repo.count_master_services(current_user.id)
    stats_map = await repo.get_review_stats([current_user.id])
    review_count, avg_rating = stats_map.get(current_user.id, (0, None))

    return MasterProfileOut(
        id=current_user.id,
        display_name=current_user.display_name,
        city=profile.city,
        about=profile.about,
        review_count=review_count,
        average_rating=avg_rating,
        services_count=services_count,
        created_at=profile.created_at,
        updated_at=profile.updated_at,
    )


async def create_service(
    repo: MasterRepository,
    *,
    current_user: User,
    payload: ServiceCreateRequest,
) -> ServiceOut:
    profile = await repo.get_profile_by_user_id(current_user.id)
    if profile is None:
        raise ConflictError("Сначала заполните профиль мастера")

    if payload.sample_photo_media_id is not None:
        if not await repo.media_exists(payload.sample_photo_media_id):
            raise NotFoundError("Фотография примера работы не найдена")

    now = _utcnow_naive()
    service = MasterService(
        master_id=current_user.id,
        title=payload.title.strip(),
        category=payload.category,
        description=payload.description.strip(),
        pricing_type=payload.pricing,
        price_amount=None if payload.pricing == ServicePricingType.AGREE else payload.price,
        price_currency="RUB",
        unit=payload.unit,
        sample_caption=payload.sample_caption.strip() if payload.sample_caption else None,
        sample_photo_media_id=payload.sample_photo_media_id,
        is_hidden=False,
        created_at=now,
        updated_at=now,
    )
    created = await repo.create_service(service)
    return _service_to_out(created)


async def list_my_services(
    repo: MasterRepository,
    *,
    current_user: User,
) -> List[ServiceOut]:
    items = await repo.list_master_services(current_user.id, include_hidden=True)
    return [_service_to_out(svc) for svc in items]


async def _get_owned_service(
    repo: MasterRepository,
    *,
    current_user: User,
    service_id: UUID,
) -> MasterService:
    svc = await repo.get_service_by_id(service_id)
    if svc is None:
        raise NotFoundError("Услуга не найдена")
    if svc.master_id != current_user.id:
        raise ForbiddenError("Услуга принадлежит другому мастеру")
    return svc


async def get_my_service(
    repo: MasterRepository,
    *,
    current_user: User,
    service_id: UUID,
) -> ServiceOut:
    svc = await _get_owned_service(repo, current_user=current_user, service_id=service_id)
    return _service_to_out(svc)


async def update_service(
    repo: MasterRepository,
    *,
    current_user: User,
    service_id: UUID,
    payload: ServiceUpdateRequest,
) -> ServiceOut:
    svc = await _get_owned_service(repo, current_user=current_user, service_id=service_id)

    if "sample_photo_media_id" in payload.model_fields_set:
        if payload.sample_photo_media_id is not None:
            if not await repo.media_exists(payload.sample_photo_media_id):
                raise NotFoundError("Фотография примера работы не найдена")
        svc.sample_photo_media_id = payload.sample_photo_media_id

    if payload.title is not None:
        svc.title = payload.title.strip()
    if payload.category is not None:
        svc.category = payload.category
    if payload.description is not None:
        svc.description = payload.description.strip()
    if payload.unit is not None:
        svc.unit = payload.unit
    if "sample_caption" in payload.model_fields_set:
        svc.sample_caption = payload.sample_caption.strip() if payload.sample_caption else None

    next_pricing = payload.pricing if payload.pricing is not None else svc.pricing_type
    next_price = payload.price if "price" in payload.model_fields_set else svc.price_amount

    if next_pricing in (ServicePricingType.FIXED, ServicePricingType.FROM):
        if next_price is None:
            raise AppException(
                status_code=422,
                code="validation_error",
                message="Укажите цену для выбранного способа расчёта",
            )
    else:
        next_price = None

    svc.pricing_type = next_pricing
    svc.price_amount = next_price
    svc.updated_at = _utcnow_naive()

    saved = await repo.save_service(svc)
    return _service_to_out(saved)


async def set_service_visibility(
    repo: MasterRepository,
    *,
    current_user: User,
    service_id: UUID,
    is_hidden: bool,
) -> ServiceOut:
    svc = await _get_owned_service(repo, current_user=current_user, service_id=service_id)
    svc.is_hidden = is_hidden
    svc.updated_at = _utcnow_naive()
    saved = await repo.save_service(svc)
    return _service_to_out(saved)


async def delete_service(
    repo: MasterRepository,
    *,
    current_user: User,
    service_id: UUID,
) -> None:
    svc = await _get_owned_service(repo, current_user=current_user, service_id=service_id)
    await repo.delete_service(svc)


async def list_catalog_services(
    repo: MasterRepository,
    *,
    search: Optional[str],
    category: Optional[str],
    city: Optional[str],
    page: int,
    page_size: int,
) -> ServiceCatalogPage:
    rows, total = await repo.list_catalog(
        search=search,
        category=category,
        city=city,
        page=page,
        page_size=page_size,
    )
    master_ids = list({user.id for _, user, _ in rows})
    stats_map = await repo.get_review_stats(master_ids)

    items = [
        ServiceCatalogItem(
            id=svc.id,
            title=svc.title,
            category=svc.category,
            description=svc.description,
            pricing=svc.pricing_type,
            price=svc.price_amount,
            currency=svc.price_currency,
            unit=svc.unit,
            sample_caption=svc.sample_caption,
            sample_photo_media_id=svc.sample_photo_media_id,
            master=_build_master_short(
                user,
                profile,
                stats_map.get(user.id, (0, None)),
            ),
            created_at=svc.created_at,
        )
        for svc, user, profile in rows
    ]
    total_pages = math.ceil(total / page_size) if total > 0 else 0
    return ServiceCatalogPage(
        items=items,
        pagination=Pagination(
            page=page,
            page_size=page_size,
            total=total,
            total_pages=total_pages,
        ),
    )


async def get_catalog_service(
    repo: MasterRepository,
    *,
    service_id: UUID,
) -> ServiceCatalogItem:
    svc = await repo.get_service_by_id(service_id)
    if svc is None or svc.is_hidden:
        raise NotFoundError("Услуга не найдена")

    user = await repo.get_user_by_id(svc.master_id)
    profile = await repo.get_profile_by_user_id(svc.master_id)
    if user is None or profile is None or user.status != UserStatus.ACTIVE:
        raise NotFoundError("Услуга не найдена")

    stats_map = await repo.get_review_stats([user.id])
    return ServiceCatalogItem(
        id=svc.id,
        title=svc.title,
        category=svc.category,
        description=svc.description,
        pricing=svc.pricing_type,
        price=svc.price_amount,
        currency=svc.price_currency,
        unit=svc.unit,
        sample_caption=svc.sample_caption,
        sample_photo_media_id=svc.sample_photo_media_id,
        master=_build_master_short(user, profile, stats_map.get(user.id, (0, None))),
        created_at=svc.created_at,
    )


async def get_public_master_page(
    repo: MasterRepository,
    *,
    master_id: UUID,
) -> MasterPublicOut:
    user = await repo.get_user_by_id(master_id)
    profile = await repo.get_profile_by_user_id(master_id)
    if user is None or profile is None or user.status != UserStatus.ACTIVE:
        raise NotFoundError("Страница мастера не найдена")

    services = await repo.list_master_services(master_id, include_hidden=False)
    stats_map = await repo.get_review_stats([master_id])
    review_count, avg_rating = stats_map.get(master_id, (0, None))
    completed_rows = await repo.get_completed_works(master_id)

    work_samples = [
        WorkSampleOut(
            service_id=svc.id,
            service_title=svc.title,
            caption=svc.sample_caption,
            photo_media_id=svc.sample_photo_media_id,
        )
        for svc in services
        if svc.sample_caption or svc.sample_photo_media_id
    ]

    return MasterPublicOut(
        id=user.id,
        display_name=user.display_name,
        city=profile.city,
        about=profile.about,
        review_count=review_count,
        average_rating=avg_rating,
        services=[_service_to_out(svc) for svc in services],
        work_samples=work_samples,
        completed_works=[CompletedWorkOut(**row) for row in completed_rows],
    )
