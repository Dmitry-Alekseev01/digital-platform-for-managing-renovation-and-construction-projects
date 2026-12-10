from typing import Dict, List, Optional, Tuple
from uuid import UUID

from sqlalchemy import func, or_, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.enums import UserStatus
from app.models.master import MasterProfile, MasterService
from app.models.media import Media
from app.models.project import Project
from app.models.review import Review
from app.models.user import User


class MasterRepository:
    def __init__(self, db: AsyncSession) -> None:
        self.db = db

    async def get_profile_by_user_id(self, user_id: UUID) -> Optional[MasterProfile]:
        result = await self.db.execute(
            select(MasterProfile).where(MasterProfile.user_id == user_id),
        )
        return result.scalar_one_or_none()

    async def save_profile(self, profile: MasterProfile) -> MasterProfile:
        self.db.add(profile)
        await self.db.commit()
        await self.db.refresh(profile)
        return profile

    async def get_user_by_id(self, user_id: UUID) -> Optional[User]:
        result = await self.db.execute(select(User).where(User.id == user_id))
        return result.scalar_one_or_none()

    async def media_exists(self, media_id: UUID) -> bool:
        result = await self.db.execute(select(Media.id).where(Media.id == media_id))
        return result.scalar_one_or_none() is not None

    async def create_service(self, service: MasterService) -> MasterService:
        self.db.add(service)
        await self.db.commit()
        await self.db.refresh(service)
        return service

    async def save_service(self, service: MasterService) -> MasterService:
        await self.db.commit()
        await self.db.refresh(service)
        return service

    async def delete_service(self, service: MasterService) -> None:
        await self.db.delete(service)
        await self.db.commit()

    async def get_service_by_id(self, service_id: UUID) -> Optional[MasterService]:
        result = await self.db.execute(
            select(MasterService).where(MasterService.id == service_id),
        )
        return result.scalar_one_or_none()

    async def list_master_services(
        self,
        master_id: UUID,
        *,
        include_hidden: bool,
    ) -> List[MasterService]:
        stmt = select(MasterService).where(MasterService.master_id == master_id)
        if not include_hidden:
            stmt = stmt.where(MasterService.is_hidden.is_(False))
        stmt = stmt.order_by(MasterService.created_at.desc())
        return list((await self.db.execute(stmt)).scalars().all())

    async def count_master_services(self, master_id: UUID) -> int:
        stmt = (
            select(func.count())
            .select_from(MasterService)
            .where(MasterService.master_id == master_id)
        )
        return int((await self.db.execute(stmt)).scalar_one())

    async def list_catalog(
        self,
        *,
        search: Optional[str],
        category: Optional[str],
        city: Optional[str],
        page: int,
        page_size: int,
    ) -> Tuple[List[Tuple[MasterService, User, MasterProfile]], int]:
        conditions = [
            MasterService.is_hidden.is_(False),
            User.status == UserStatus.ACTIVE,
        ]
        if category:
            conditions.append(MasterService.category == category)
        if city:
            conditions.append(MasterProfile.city == city)
        if search and search.strip():
            words = search.strip().split()
            for word in words:
                pattern = f"%{word}%"
                conditions.append(
                    or_(
                        MasterService.title.ilike(pattern),
                        MasterService.category.ilike(pattern),
                        MasterService.description.ilike(pattern),
                        User.display_name.ilike(pattern),
                    )
                )

        base_join = (
            select(MasterService, User, MasterProfile)
            .join(User, User.id == MasterService.master_id)
            .join(MasterProfile, MasterProfile.user_id == User.id)
            .where(*conditions)
        )

        count_stmt = (
            select(func.count())
            .select_from(MasterService)
            .join(User, User.id == MasterService.master_id)
            .join(MasterProfile, MasterProfile.user_id == User.id)
            .where(*conditions)
        )
        total = int((await self.db.execute(count_stmt)).scalar_one())

        offset = (page - 1) * page_size
        items_stmt = (
            base_join.order_by(MasterService.created_at.desc()).offset(offset).limit(page_size)
        )
        rows = (await self.db.execute(items_stmt)).all()
        return [(svc, user, profile) for svc, user, profile in rows], total

    async def get_review_stats(
        self,
        master_ids: List[UUID],
    ) -> Dict[UUID, Tuple[int, Optional[float]]]:
        if not master_ids:
            return {}
        stmt = (
            select(
                Review.contractor_id,
                func.count(Review.id),
                func.avg(Review.rating),
            )
            .where(
                Review.contractor_id.in_(master_ids),
                Review.is_hidden.is_(False),
            )
            .group_by(Review.contractor_id)
        )
        rows = (await self.db.execute(stmt)).all()
        stats: Dict[UUID, Tuple[int, Optional[float]]] = {}
        for contractor_id, count, avg_rating in rows:
            rounded = round(float(avg_rating), 1) if avg_rating is not None else None
            stats[contractor_id] = (int(count), rounded)
        return stats

    async def get_completed_works(self, master_id: UUID) -> List[dict]:
        stmt = (
            select(Review, Project, User)
            .join(Project, Project.id == Review.project_id)
            .join(User, User.id == Review.customer_id)
            .where(
                Review.contractor_id == master_id,
                Review.is_hidden.is_(False),
            )
            .order_by(Review.created_at.desc())
        )
        rows = (await self.db.execute(stmt)).all()
        return [
            {
                "project_id": project.id,
                "title": project.title,
                "client_name": customer.display_name,
                "rating": review.rating,
                "comment": review.text,
                "completed_at": project.completed_at or review.created_at,
            }
            for review, project, customer in rows
        ]
