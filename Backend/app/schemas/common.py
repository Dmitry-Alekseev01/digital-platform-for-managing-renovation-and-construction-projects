from decimal import Decimal
from typing import Any, Dict, List, Optional
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, field_validator


class CamelModel(BaseModel):
    model_config = ConfigDict(from_attributes=True, populate_by_name=True)


class MediaReference(CamelModel):
    media_id: UUID = Field(alias="mediaId")
    url: str


class MessageResponse(CamelModel):
    message: str


class ErrorResponse(CamelModel):
    code: str
    message: str
    details: Optional[Dict[str, Any]] = None


class ValidationErrorItem(CamelModel):
    field: str
    message: str


class ValidationErrorResponse(CamelModel):
    code: str = "validation_error"
    message: str = "Проверьте корректность переданных данных"
    errors: List[ValidationErrorItem]


class Pagination(CamelModel):
    page: int = Field(ge=1)
    page_size: int = Field(alias="pageSize", ge=1)
    total: int = Field(ge=0)
    total_pages: int = Field(alias="totalPages", ge=0)


class Money(CamelModel):
    amount: Decimal = Field(ge=0, le=Decimal("9999999999.99"))
    currency: str = Field(
        default="RUB",
        min_length=3,
        max_length=3,
        pattern=r"^[A-Z]{3}$",
    )

    @field_validator("amount")
    @classmethod
    def validate_amount_scale(cls, value: Decimal) -> Decimal:
        exponent = value.as_tuple().exponent
        if isinstance(exponent, int) and exponent < -2:
            raise ValueError("Допускается не более 2 знаков после запятой")
        return value
