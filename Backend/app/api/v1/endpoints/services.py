from typing import List, Optional
from uuid import UUID

from fastapi import APIRouter, Depends, Query

from app.api.dependencies import get_master_repository
from app.repositories.master_repository import MasterRepository
from app.schemas.master import (
    SERVICE_CATEGORIES,
    ServiceCatalogItem,
    ServiceCatalogPage,
    ServiceCategory,
)
from app.services import master_service

router = APIRouter(prefix="/services", tags=["Services Catalog"])


@router.get(
    "/categories",
    response_model=List[str],
    summary="Получить категории услуг",
)
async def list_service_categories() -> List[str]:
    return list(SERVICE_CATEGORIES)


@router.get(
    "",
    response_model=ServiceCatalogPage,
    summary="Поиск и каталог услуг мастеров",
)
async def list_catalog_services(
    page: int = Query(default=1, ge=1),
    page_size: int = Query(default=20, alias="pageSize", ge=1, le=100),
    search: Optional[str] = Query(default=None, max_length=200),
    category: Optional[ServiceCategory] = Query(default=None),
    city: Optional[str] = Query(default=None, max_length=100),
    repo: MasterRepository = Depends(get_master_repository),
) -> ServiceCatalogPage:
    return await master_service.list_catalog_services(
        repo,
        search=search,
        category=category,
        city=city,
        page=page,
        page_size=page_size,
    )


@router.get(
    "/{service_id}",
    response_model=ServiceCatalogItem,
    summary="Получить публичную карточку услуги",
)
async def get_catalog_service(
    service_id: UUID,
    repo: MasterRepository = Depends(get_master_repository),
) -> ServiceCatalogItem:
    return await master_service.get_catalog_service(repo, service_id=service_id)
