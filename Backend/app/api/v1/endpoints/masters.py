from typing import List
from uuid import UUID

from fastapi import APIRouter, Depends, status

from app.api.dependencies import get_current_user, get_master_repository, require_roles
from app.core.exceptions import AppException
from app.models.enums import UserRole
from app.models.user import User
from app.repositories.master_repository import MasterRepository
from app.schemas.master import (
    MasterProfileOut,
    MasterProfileUpsertRequest,
    MasterPublicOut,
    ServiceCreateRequest,
    ServiceOut,
    ServiceUpdateRequest,
    ServiceVisibilityRequest,
)
from app.services import master_service

router = APIRouter(prefix="/masters", tags=["Masters"])


@router.get(
    "/me/profile",
    response_model=MasterProfileOut,
    summary="Получить свой профиль мастера",
)
async def get_my_master_profile(
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: MasterRepository = Depends(get_master_repository),
) -> MasterProfileOut:
    return await master_service.get_my_profile(repo, current_user=current_user)


@router.put(
    "/me/profile",
    response_model=MasterProfileOut,
    summary="Оформить или обновить профиль мастера",
)
async def upsert_my_master_profile(
    payload: MasterProfileUpsertRequest,
    current_user: User = Depends(get_current_user),
    repo: MasterRepository = Depends(get_master_repository),
) -> MasterProfileOut:
    return await master_service.upsert_my_profile(
        repo,
        current_user=current_user,
        payload=payload,
    )


@router.get(
    "/me/services",
    response_model=List[ServiceOut],
    summary="Получить список своих услуг (включая скрытые)",
)
async def list_my_services(
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: MasterRepository = Depends(get_master_repository),
) -> List[ServiceOut]:
    return await master_service.list_my_services(repo, current_user=current_user)


@router.post(
    "/me/services",
    response_model=ServiceOut,
    status_code=status.HTTP_201_CREATED,
    summary="Создать и опубликовать услугу мастера",
)
async def create_my_service(
    payload: ServiceCreateRequest,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: MasterRepository = Depends(get_master_repository),
) -> ServiceOut:
    return await master_service.create_service(
        repo,
        current_user=current_user,
        payload=payload,
    )


@router.get(
    "/me/services/{service_id}",
    response_model=ServiceOut,
    summary="Получить карточку своей услуги",
)
async def get_my_service(
    service_id: UUID,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: MasterRepository = Depends(get_master_repository),
) -> ServiceOut:
    return await master_service.get_my_service(
        repo,
        current_user=current_user,
        service_id=service_id,
    )


@router.patch(
    "/me/services/{service_id}",
    response_model=ServiceOut,
    summary="Редактировать свою услугу",
)
async def update_my_service(
    service_id: UUID,
    payload: ServiceUpdateRequest,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: MasterRepository = Depends(get_master_repository),
) -> ServiceOut:
    if not payload.model_fields_set:
        raise AppException(
            status_code=422,
            code="validation_error",
            message="Не переданы поля для обновления",
        )
    return await master_service.update_service(
        repo,
        current_user=current_user,
        service_id=service_id,
        payload=payload,
    )


@router.patch(
    "/me/services/{service_id}/visibility",
    response_model=ServiceOut,
    summary="Скрыть услугу из каталога или вернуть в каталог",
)
async def set_my_service_visibility(
    service_id: UUID,
    payload: ServiceVisibilityRequest,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: MasterRepository = Depends(get_master_repository),
) -> ServiceOut:
    return await master_service.set_service_visibility(
        repo,
        current_user=current_user,
        service_id=service_id,
        is_hidden=payload.is_hidden,
    )


@router.delete(
    "/me/services/{service_id}",
    status_code=status.HTTP_204_NO_CONTENT,
    summary="Удалить услугу мастера",
)
async def delete_my_service(
    service_id: UUID,
    current_user: User = Depends(require_roles(UserRole.CONTRACTOR)),
    repo: MasterRepository = Depends(get_master_repository),
) -> None:
    await master_service.delete_service(
        repo,
        current_user=current_user,
        service_id=service_id,
    )
    return None


@router.get(
    "/{master_id}",
    response_model=MasterPublicOut,
    summary="Получить публичную страницу мастера",
)
async def get_public_master_page(
    master_id: UUID,
    repo: MasterRepository = Depends(get_master_repository),
) -> MasterPublicOut:
    return await master_service.get_public_master_page(repo, master_id=master_id)
