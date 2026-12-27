from typing import Dict, List, Optional, Tuple
from uuid import UUID

from sqlalchemy import func, or_, select, update
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.chat import ChatMessage
from app.models.project import Project, ProjectResponse
from app.models.user import User


class ChatRepository:
    def __init__(self, db: AsyncSession) -> None:
        self.db = db

    async def get_project_by_id(self, project_id: UUID) -> Optional[Project]:
        result = await self.db.execute(select(Project).where(Project.id == project_id))
        return result.scalar_one_or_none()

    async def get_response(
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

    async def list_user_thread_refs(
        self,
        *,
        user_id: UUID,
    ) -> List[Tuple[Project, UUID, Optional[ProjectResponse]]]:
        proj_stmt = select(Project).where(
            or_(Project.customer_id == user_id, Project.contractor_id == user_id),
        )
        resp_stmt = select(ProjectResponse).where(ProjectResponse.contractor_id == user_id)

        user_projects = list((await self.db.execute(proj_stmt)).scalars().all())
        my_responses = list((await self.db.execute(resp_stmt)).scalars().all())

        projects_map: Dict[UUID, Project] = {p.id: p for p in user_projects}
        missing_pids = [r.project_id for r in my_responses if r.project_id not in projects_map]
        if missing_pids:
            extra = (
                (await self.db.execute(select(Project).where(Project.id.in_(missing_pids))))
                .scalars()
                .all()
            )
            for proj in extra:
                projects_map[proj.id] = proj

        customer_pids = [p.id for p in user_projects if p.customer_id == user_id]
        all_responses: List[ProjectResponse] = list(my_responses)
        if customer_pids:
            cust_resps = (
                (
                    await self.db.execute(
                        select(ProjectResponse).where(
                            ProjectResponse.project_id.in_(customer_pids)
                        ),
                    )
                )
                .scalars()
                .all()
            )
            seen_ids = {r.id for r in all_responses}
            for resp in cust_resps:
                if resp.id not in seen_ids:
                    all_responses.append(resp)

        refs_map: Dict[Tuple[UUID, UUID], Tuple[Project, UUID, Optional[ProjectResponse]]] = {}
        for resp in all_responses:
            proj = projects_map.get(resp.project_id)
            if proj is None:
                continue
            if proj.customer_id == user_id or resp.contractor_id == user_id:
                refs_map[(proj.id, resp.contractor_id)] = (proj, resp.contractor_id, resp)

        for proj in projects_map.values():
            if proj.contractor_id is not None and (
                proj.customer_id == user_id or proj.contractor_id == user_id
            ):
                key = (proj.id, proj.contractor_id)
                if key not in refs_map:
                    refs_map[key] = (proj, proj.contractor_id, None)

        return list(refs_map.values())

    async def get_users_map(self, user_ids: List[UUID]) -> Dict[UUID, User]:
        if not user_ids:
            return {}
        result = await self.db.execute(select(User).where(User.id.in_(user_ids)))
        return {u.id: u for u in result.scalars().all()}

    async def get_thread_stats_for_user(
        self,
        *,
        pairs: List[Tuple[UUID, UUID]],
        current_user_id: UUID,
    ) -> Tuple[Dict[Tuple[UUID, UUID], ChatMessage], Dict[Tuple[UUID, UUID], int]]:
        if not pairs:
            return {}, {}

        project_ids = list({pid for pid, _ in pairs})
        pair_set = set(pairs)

        msg_stmt = (
            select(ChatMessage)
            .where(ChatMessage.project_id.in_(project_ids))
            .order_by(ChatMessage.created_at.desc())
        )
        all_msgs = list((await self.db.execute(msg_stmt)).scalars().all())

        last_messages: Dict[Tuple[UUID, UUID], ChatMessage] = {}
        unread_counts: Dict[Tuple[UUID, UUID], int] = {}
        for msg in all_msgs:
            key = (msg.project_id, msg.contractor_id)
            if key not in pair_set:
                continue
            if key not in last_messages:
                last_messages[key] = msg
            if msg.sender_id != current_user_id and not msg.is_read:
                unread_counts[key] = unread_counts.get(key, 0) + 1

        return last_messages, unread_counts

    async def list_messages(
        self,
        *,
        project_id: UUID,
        contractor_id: UUID,
        page: int,
        page_size: int,
    ) -> Tuple[List[ChatMessage], int]:
        conditions = [
            ChatMessage.project_id == project_id,
            ChatMessage.contractor_id == contractor_id,
        ]
        count_stmt = select(func.count()).select_from(ChatMessage).where(*conditions)
        total = int((await self.db.execute(count_stmt)).scalar_one())

        offset = (page - 1) * page_size
        items_stmt = (
            select(ChatMessage)
            .where(*conditions)
            .order_by(ChatMessage.created_at.asc())
            .offset(offset)
            .limit(page_size)
        )
        items = list((await self.db.execute(items_stmt)).scalars().all())
        return items, total

    async def create_message(self, message: ChatMessage) -> ChatMessage:
        self.db.add(message)
        await self.db.commit()
        await self.db.refresh(message)
        return message

    async def mark_thread_as_read(
        self,
        *,
        project_id: UUID,
        contractor_id: UUID,
        reader_id: UUID,
    ) -> int:
        stmt = (
            update(ChatMessage)
            .where(
                ChatMessage.project_id == project_id,
                ChatMessage.contractor_id == contractor_id,
                ChatMessage.sender_id != reader_id,
                ChatMessage.is_read.is_(False),
            )
            .values(is_read=True)
        )
        result = await self.db.execute(stmt)
        await self.db.commit()
        return int(result.rowcount or 0)
