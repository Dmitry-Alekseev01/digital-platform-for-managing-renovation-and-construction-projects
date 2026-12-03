from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse

from app.api.v1.endpoints.health import router as health_router
from app.api.v1.router import api_router
from app.core.config import settings
from app.core.exceptions import AppException
from app.schemas.common import ErrorResponse, ValidationErrorItem, ValidationErrorResponse


def create_app() -> FastAPI:
    app = FastAPI(
        title="API цифровой платформы управления ремонтными и строительными работами",
        version="1.0.0",
        debug=settings.DEBUG,
    )

    app.add_middleware(
        CORSMiddleware,
        allow_origins=settings.cors_origins_list,
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    @app.exception_handler(AppException)
    async def app_exception_handler(_: Request, exc: AppException) -> JSONResponse:
        body = ErrorResponse(
            code=exc.code,
            message=exc.message,
            details=exc.details,
        )
        return JSONResponse(
            status_code=exc.status_code,
            content=body.model_dump(exclude_none=True),
        )

    @app.exception_handler(RequestValidationError)
    async def validation_exception_handler(
        _: Request,
        exc: RequestValidationError,
    ) -> JSONResponse:
        items = [
            ValidationErrorItem(
                field=".".join(str(part) for part in err["loc"] if part != "body"),
                message=err["msg"],
            )
            for err in exc.errors()
        ]
        body = ValidationErrorResponse(errors=items)
        return JSONResponse(status_code=422, content=body.model_dump())

    app.include_router(health_router)
    app.include_router(api_router, prefix="/api/v1")

    return app


app = create_app()
