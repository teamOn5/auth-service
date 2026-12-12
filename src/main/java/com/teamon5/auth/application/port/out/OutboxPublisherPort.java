package com.teamon5.auth.application.port.out;

public interface OutboxPublisherPort {

    /** 인증 서비스 안에서만 쓰는 감사용 이벤트를 보낸다. 요청 처리 중에 부르고, 실패하면 요청을 되돌린다. */
    void publishPending();

    /**
     * 다른 서비스가 받는 이벤트를 보낸다. 브로커 장애가 로그인 같은 요청을 막지 않도록 요청 경로와 분리하고,
     * 보내지 못한 이벤트는 다음 호출에서 다시 보낸다.
     */
    void publishExternalPending();
}
