from datetime import datetime
from decimal import Decimal
from typing import List, Literal, Optional
from uuid import UUID

from pydantic import Field, field_validator, model_validator

from app.models.enums import ServicePricingType
from app.schemas.common import CamelModel, Pagination

SERVICE_CATEGORIES = (
    "Электрика",
    "Сантехника",
    "Отделка",
    "Сборка мебели",
)

ServiceCategory = Literal[
    "Электрика",
    "Сантехника",
    "Отделка",
    "Сборка мебели",
]

ServiceUnit = Literal[
    "за штуку",
    "за точку",
    "за м²",
    "за работу",
    "за час",
]


class MasterProfileUpsertRequest(CamelModel):
    display_name: str = Field(alias="displayName", min_length=1, max_length=120)
    city: str = Field(min_length=1, max_length=100)
    about: str = Field(default="", max_length=2000)


class MasterShortOut(CamelModel):
    id: UUID
    display_name: str = Field(alias="displayName")
    city: str
    review_count: int = Field(default=0, alias="reviewCount", ge=0)
    average_rating: Optional[float] = Field(default=None, alias="averageRating")


class MasterProfileOut(MasterShortOut):
    about: str
    services_count: int = Field(default=0, alias="servicesCount", ge=0)
    created_at: datetime = Field(alias="createdAt")
    updated_at: datetime = Field(alias="updatedAt")


class ServiceCreateRequest(CamelModel):
    title: str = Field(min_length=2, max_length=160)
    category: ServiceCategory
    description: str = Field(min_length=1, max_length=5000)
    pricing: ServicePricingType = ServicePricingType.FIXED
    price: Optional[Decimal] = Field(
        default=None,
        gt=0,
        le=Decimal("9999999999.99"),
    )
    unit: ServiceUnit = "за штуку"
    sample_caption: Optional[str] = Field(
        default=None,
        alias="sampleCaption",
        max_length=2000,
    )
    sample_photo_media_id: Optional[UUID] = Field(
        default=None,
        alias="samplePhotoMediaId",
    )

    @field_validator("price")
    @classmethod
    def validate_price_scale(cls, value: Optional[Decimal]) -> Optional[Decimal]:
        if value is not None:
            exponent = value.as_tuple().exponent
            if isinstance(exponent, int) and exponent < -2:
                raise ValueError("Допускается не более 2 знаков после запятой")
        return value

    @model_validator(mode="after")
    def validate_pricing(self) -> "ServiceCreateRequest":
        if self.pricing in (ServicePricingType.FIXED, ServicePricingType.FROM):
            if self.price is None:
                raise ValueError("Укажите цену для выбранного способа расчёта")
        elif self.pricing == ServicePricingType.AGREE:
            self.price = None
        return self


class ServiceUpdateRequest(CamelModel):
    title: Optional[str] = Field(default=None, min_length=2, max_length=160)
    category: Optional[ServiceCategory] = None
    description: Optional[str] = Field(default=None, min_length=1, max_length=5000)
    pricing: Optional[ServicePricingType] = None
    price: Optional[Decimal] = Field(
        default=None,
        gt=0,
        le=Decimal("9999999999.99"),
    )
    unit: Optional[ServiceUnit] = None
    sample_caption: Optional[str] = Field(
        default=None,
        alias="sampleCaption",
        max_length=2000,
    )
    sample_photo_media_id: Optional[UUID] = Field(
        default=None,
        alias="samplePhotoMediaId",
    )

    @field_validator("price")
    @classmethod
    def validate_price_scale(cls, value: Optional[Decimal]) -> Optional[Decimal]:
        if value is not None:
            exponent = value.as_tuple().exponent
            if isinstance(exponent, int) and exponent < -2:
                raise ValueError("Допускается не более 2 знаков после запятой")
        return value


class ServiceVisibilityRequest(CamelModel):
    is_hidden: bool = Field(alias="isHidden")


class ServiceOut(CamelModel):
    id: UUID
    master_id: UUID = Field(alias="masterId")
    title: str
    category: str
    description: str
    pricing: ServicePricingType
    price: Optional[Decimal] = None
    currency: str = "RUB"
    unit: str
    sample_caption: Optional[str] = Field(default=None, alias="sampleCaption")
    sample_photo_media_id: Optional[UUID] = Field(
        default=None,
        alias="samplePhotoMediaId",
    )
    is_hidden: bool = Field(alias="isHidden")
    created_at: datetime = Field(alias="createdAt")
    updated_at: datetime = Field(alias="updatedAt")


class ServiceCatalogItem(CamelModel):
    id: UUID
    title: str
    category: str
    description: str
    pricing: ServicePricingType
    price: Optional[Decimal] = None
    currency: str = "RUB"
    unit: str
    sample_caption: Optional[str] = Field(default=None, alias="sampleCaption")
    sample_photo_media_id: Optional[UUID] = Field(
        default=None,
        alias="samplePhotoMediaId",
    )
    master: MasterShortOut
    created_at: datetime = Field(alias="createdAt")


class ServiceCatalogPage(CamelModel):
    items: List[ServiceCatalogItem]
    pagination: Pagination


class WorkSampleOut(CamelModel):
    service_id: UUID = Field(alias="serviceId")
    service_title: str = Field(alias="serviceTitle")
    caption: Optional[str] = None
    photo_media_id: Optional[UUID] = Field(default=None, alias="photoMediaId")


class CompletedWorkOut(CamelModel):
    project_id: UUID = Field(alias="projectId")
    title: str
    client_name: str = Field(alias="clientName")
    rating: int
    comment: str
    completed_at: datetime = Field(alias="completedAt")


class MasterPublicOut(MasterShortOut):
    about: str
    services: List[ServiceOut]
    work_samples: List[WorkSampleOut] = Field(alias="workSamples")
    completed_works: List[CompletedWorkOut] = Field(alias="completedWorks")
