from datetime import datetime, timedelta, timezone

import jwt

from app.core.config import settings
from app.core.security import (
    create_access_token,
    create_refresh_token,
    decode_token,
    hash_password,
    verify_password,
)


def test_password_hashing_and_verification() -> None:
    plain = "MySuperSecret123!"
    hashed_1 = hash_password(plain)
    hashed_2 = hash_password(plain)

    assert hashed_1 != plain
    assert hashed_1 != hashed_2
    assert verify_password(plain, hashed_1) is True
    assert verify_password("WrongPassword", hashed_1) is False


def test_access_and_refresh_tokens_type_isolation() -> None:
    user_id = "11111111-1111-1111-1111-111111111111"
    access = create_access_token(user_id=user_id, role="customer")
    refresh = create_refresh_token(user_id=user_id)

    access_payload = decode_token(access, expected_type="access")
    assert access_payload is not None
    assert access_payload["sub"] == user_id
    assert access_payload["role"] == "customer"

    refresh_payload = decode_token(refresh, expected_type="refresh")
    assert refresh_payload is not None
    assert refresh_payload["sub"] == user_id

    assert decode_token(access, expected_type="refresh") is None
    assert decode_token(refresh, expected_type="access") is None


def test_decode_token_rejects_expired_and_invalid() -> None:
    expired_payload = {
        "sub": "11111111-1111-1111-1111-111111111111",
        "type": "access",
        "exp": datetime.now(timezone.utc) - timedelta(minutes=5),
    }
    expired_token = jwt.encode(
        expired_payload,
        settings.SECRET_KEY,
        algorithm=settings.ALGORITHM,
    )
    assert decode_token(expired_token, expected_type="access") is None
    assert decode_token("not.a.jwt", expected_type="access") is None

    wrong_secret_token = jwt.encode(
        {
            "sub": "11111111-1111-1111-1111-111111111111",
            "type": "access",
            "exp": datetime.now(timezone.utc) + timedelta(minutes=5),
        },
        "completely-wrong-secret-key-32-chars",
        algorithm=settings.ALGORITHM,
    )
    assert decode_token(wrong_secret_token, expected_type="access") is None


def test_decode_token_rejects_missing_subject() -> None:
    token_without_sub = jwt.encode(
        {
            "type": "access",
            "exp": datetime.now(timezone.utc) + timedelta(minutes=5),
        },
        settings.SECRET_KEY,
        algorithm=settings.ALGORITHM,
    )
    assert decode_token(token_without_sub, expected_type="access") is None
