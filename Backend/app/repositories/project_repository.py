from typing import Dict, List, Optional, Tuple
from uuid import UUID

from sqlalchemy import func, or_, select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.enums import ProjectStatus
from app.models.media import Media
from app.models.project import Project, ProjectResponse
from app.models.user import User


class ProjectRepository:
    def __init__(self, db: AsyncSession) -> None:
        self.db = db

    async def create(self, project: Project) -> Project:
        self.db.add(project)
        await self.db.commit()
        await self.db.refresh(project)
        return project

    async def save(self, project: Project) -> Project:
        await self.db.commit()
        await self.db.refresh(project)
        return project

    async def get_by_id(self, project_id: UUID) -> Optional[Project]:
        result = await self.db.execute(select(Project).where(Project.id == project_id))
        return result.scalar_one_or_none()

    async def list_by_participant(
        self,
        *,
        user_id: UUID,
        as_customer: bool,
        status_filter: Optional[ProjectStatus],
        page: int,
        page_size: int,
    ) -> Tuple[List[Project], int]:
        owner_col = Project.customer_id if as_customer else Project.contractor_id
        conditions = [owner_col == user_id]
        if status_filter is not None:
            conditions.append(Project.status == status_filter)
        return await self._paginate(conditions, page=page, page_size=page_size)

    async def list_available(
        self,
        *,
        search: Optional[str],
        page: int,
        page_size: int,
    ) -> Tuple[List[Project], int]:
        conditions = [Project.status == ProjectStatus.PUBLISHED]
        if search and search.strip():
            pattern = f"%{search.strip()}%"
            conditions.append(
                or_(
                    Project.title.ilike(pattern),
                    Project.description.ilike(pattern),
                )
            )
        return await self._paginate(conditions, page=page, page_size=page_size)

    async def _paginate(
        self,
        conditions: list,
        *,
        page: int,
        page_size: int,
    ) -> Tuple[List[Project], int]:
        count_stmt = select(func.count()).select_from(Project).where(*conditions)
        total = int((await self.db.execute(count_stmt)).scalar_one())

        offset = (page - 1) * page_size
        items_stmt = (
            select(Project)
            .where(*conditions)
            .order_by(Project.created_at.desc())
            .offset(offset)
            .limit(page_size)
        )
        items = list((await self.db.execute(items_stmt)).scalars().all())
        return items, total

    async def get_response_counts(self, project_ids: List[UUID]) -> Dict[UUID, int]:
        if not project_ids:
            return {}
        stmt = (
            select(ProjectResponse.project_id, func.count(ProjectResponse.id))
            .where(ProjectResponse.project_id.in_(project_ids))
            .group_by(ProjectResponse.project_id)
        )
        rows = (await self.db.execute(stmt)).all()
        return {project_id: int(count) for project_id, count in rows}

    async def get_users_map(self, user_ids: List[UUID]) -> Dict[UUID, User]:
        if not user_ids:
            return {}
        result = await self.db.execute(select(User).where(User.id.in_(user_ids)))
        users = result.scalars().all()
        return {user.id: user for user in users}

    async def get_media_map(self, media_ids: List[UUID]) -> Dict[UUID, Media]:
        if not media_ids:
            return {}
        result = await self.db.execute(select(Media).where(Media.id.in_(media_ids)))
        items = result.scalars().all()
        return {item.id: item for item in items}
