package com.teamon5.auth.application.port.out;

/**
 * 폐기한 access 토큰을 gateway 블랙리스트에 남긴다.
 * gateway 는 요청마다 같은 키를 조회해 폐기된 토큰을 거른다.
 */
public interface AccessTokenRevocationPort {

    void revoke(String accessTokenId);
}
