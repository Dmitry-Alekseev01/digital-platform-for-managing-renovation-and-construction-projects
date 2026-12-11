from datetime import datetime
from typing import Dict, List, Optional, Tuple
from uuid import UUID

from sqlalchemy import func, select, update
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.enums import ProjectStatus, ResponseStatus
from app.models.project import Project, ProjectResponse
from app.models.review import Review
from app.models.user import User


class ResponseRepository:
    def __init__(self, db: AsyncSession) -> None:
        self.db = db

    async def create(self, response: ProjectResponse) -> ProjectResponse:
        self.db.add(response)
        await self.db.commit()
        await self.db.refresh(response)
        return response

    async def get_by_id(self, response_id: UUID) -> Optional[ProjectResponse]:
        result = await self.db.execute(
            select(ProjectResponse).where(ProjectResponse.id == response_id),
        )
        return result.scalar_one_or_none()

    async def get_by_project_and_contractor(
        self,
        project_id: UUID,
        contractor_id: UUID,
    ) -> Optional[ProjectResponse]:
        result = await self.db.execute(
            select(ProjectResponse).where(
                ProjectResponse.project_id == project_id,
                ProjectResponse.contractor_id == contractor_id,
            ),
        )
        return result.scalar_one_or_none()

    async def list_for_project(
        self,
        *,
        project_id: UUID,
        status_filter: Optional[ResponseStatus],
        page: int,
        page_size: int,
    ) -> Tuple[List[ProjectResponse], int]:
        conditions = [ProjectResponse.project_id == project_id]
        if status_filter is not None:
            conditions.append(ProjectResponse.status == status_filter)
        return await self._paginate(conditions, page=page, page_size=page_size)

    async def list_for_contractor(
        self,
        *,
        contractor_id: UUID,
        status_filter: Optional[ResponseStatus],
        page: int,
        page_size: int,
    ) -> Tuple[List[ProjectResponse], int]:
        conditions = [ProjectResponse.contractor_id == contractor_id]
        if status_filter is not None:
            conditions.append(ProjectResponse.status == status_filter)
        return await self._paginate(conditions, page=page, page_size=page_size)

    async def _paginate(
        self,
        conditions: list,
        *,
        page: int,
        page_size: int,
    ) -> Tuple[List[ProjectResponse], int]:
        count_stmt = select(func.count()).select_from(ProjectResponse).where(*conditions)
        total = int((await self.db.execute(count_stmt)).scalar_one())

        offset = (page - 1) * page_size
        items_stmt = (
            select(ProjectResponse)
            .where(*conditions)
            .order_by(ProjectResponse.created_at.desc())
            .offset(offset)
            .limit(page_size)
        )
        items = list((await self.db.execute(items_stmt)).scalars().all())
        return items, total

    async def select_contractor(
        self,
        *,
        project: Project,
        selected_response: ProjectResponse,
        updated_at: datetime,
    ) -> Project:
        project.contractor_id = selected_response.contractor_id
        project.status = ProjectStatus.CONTRACTOR_SELECTED
        project.updated_at = updated_at
        selected_response.status = ResponseStatus.SELECTED

        await self.db.execute(
            update(ProjectResponse)
            .where(
                ProjectResponse.project_id == project.id,
                ProjectResponse.id != selected_response.id,
            )
            .values(status=ResponseStatus.NOT_SELECTED),
        )
        await self.db.commit()
        await self.db.refresh(project)
        return project

    async def get_users_map(self, user_ids: List[UUID]) -> Dict[UUID, User]:
        if not user_ids:
            return {}
        result = await self.db.execute(select(User).where(User.id.in_(user_ids)))
        users = result.scalars().all()
        return {user.id: user for user in users}

    async def get_review_stats(
        self,
        contractor_ids: List[UUID],
    ) -> Dict[UUID, Tuple[int, Optional[float]]]:
        if not contractor_ids:
            return {}
        stmt = (
            select(
                Review.contractor_id,
                func.count(Review.id),
                func.avg(Review.rating),
            )
            .where(
                Review.contractor_id.in_(contractor_ids),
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
