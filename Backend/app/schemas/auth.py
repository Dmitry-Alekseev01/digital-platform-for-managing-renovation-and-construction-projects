from typing import Literal, Optional

from pydantic import EmailStr, Field

from app.schemas.common import CamelModel
from app.schemas.user import UserPrivate


class RegisterRequest(CamelModel):
    display_name: str = Field(alias="displayName", min_length=1, max_length=120)
    email: EmailStr
    password: str = Field(min_length=8, max_length=128)
    role: Literal["customer", "contractor"]


class LoginRequest(CamelModel):
    email: EmailStr
    password: str


class RefreshRequest(CamelModel):
    refresh_token: str = Field(alias="refreshToken")


class LogoutRequest(CamelModel):
    refresh_token: Optional[str] = Field(default=None, alias="refreshToken")


class AuthTokens(CamelModel):
    access_token: str = Field(alias="accessToken")
    refresh_token: str = Field(alias="refreshToken")
    token_type: str = Field(default="Bearer", alias="tokenType")
    expires_in: int = Field(alias="expiresIn")


class AuthResponse(AuthTokens):
    user: UserPrivate
