from fastapi import APIRouter

from app.api.v1.endpoints import auth, chats, masters, plans, projects, responses, services, users

api_router = APIRouter()
api_router.include_router(auth.router)
api_router.include_router(users.router)
api_router.include_router(projects.router)
api_router.include_router(responses.router)
api_router.include_router(plans.router)
api_router.include_router(chats.router)
api_router.include_router(masters.router)
api_router.include_router(services.router)
