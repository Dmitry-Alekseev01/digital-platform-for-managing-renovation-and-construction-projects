import uuid
from datetime import datetime, timezone

from sqlalchemy import Boolean, Column, DateTime, Enum, ForeignKey, Numeric, String, Text
from sqlalchemy.dialects.postgresql import UUID
from sqlalchemy.orm import relationship

from app.db.session import Base
from app.models.enums import ServicePricingType


def _utcnow_naive() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


class MasterProfile(Base):
    __tablename__ = "master_profiles"

    id = Column(UUID(as_uuid=True), primary_key=True, default=uuid.uuid4)
    user_id = Column(
        UUID(as_uuid=True),
        ForeignKey("users.id", ondelete="CASCADE"),
        unique=True,
        index=True,
        nullable=False,
    )
    city = Column(String(100), nullable=False)
    about = Column(Text, default="", nullable=False)
    created_at = Column(DateTime, default=_utcnow_naive, nullable=False)
    updated_at = Column(
        DateTime,
        default=_utcnow_naive,
        onupdate=_utcnow_naive,
        nullable=False,
    )

    user = relationship("User")


class MasterService(Base):
    __tablename__ = "master_services"

    id = Column(UUID(as_uuid=True), primary_key=True, default=uuid.uuid4)
    master_id = Column(
        UUID(as_uuid=True),
        ForeignKey("users.id", ondelete="CASCADE"),
        index=True,
        nullable=False,
    )
    title = Column(String(160), nullable=False)
    category = Column(String(100), index=True, nullable=False)
    description = Column(Text, nullable=False)
    pricing_type = Column(
        Enum(ServicePricingType, name="service_pricing_type", native_enum=False),
        default=ServicePricingType.FIXED,
        nullable=False,
    )
    price_amount = Column(Numeric(12, 2), nullable=True)
    price_currency = Column(String(3), default="RUB", nullable=False)
    unit = Column(String(50), default="за штуку", nullable=False)
    sample_caption = Column(Text, nullable=True)
    sample_photo_media_id = Column(
        UUID(as_uuid=True),
        ForeignKey("media.id", ondelete="SET NULL"),
        nullable=True,
    )
    is_hidden = Column(Boolean, default=False, index=True, nullable=False)
    created_at = Column(DateTime, default=_utcnow_naive, nullable=False)
    updated_at = Column(
        DateTime,
        default=_utcnow_naive,
        onupdate=_utcnow_naive,
        nullable=False,
    )

    master = relationship("User")
