from typing import Any, Dict, Optional


class AppException(Exception):
    def __init__(
        self,
        status_code: int,
        code: str,
        message: str,
        details: Optional[Dict[str, Any]] = None,
    ) -> None:
        self.status_code = status_code
        self.code = code
        self.message = message
        self.details = details
        super().__init__(message)


class UnauthorizedError(AppException):
    def __init__(self, message: str = "Требуется авторизация") -> None:
        super().__init__(status_code=401, code="unauthorized", message=message)


class ForbiddenError(AppException):
    def __init__(self, message: str = "Недостаточно прав") -> None:
        super().__init__(status_code=403, code="forbidden", message=message)


class NotFoundError(AppException):
    def __init__(self, message: str = "Ресурс не найден") -> None:
        super().__init__(status_code=404, code="not_found", message=message)


class ConflictError(AppException):
    def __init__(self, message: str = "Конфликт состояния ресурса") -> None:
        super().__init__(status_code=409, code="resource_conflict", message=message)
