package com.mypetlog.mypetlogapi.chat.realtime;

import com.mypetlog.common.core.security.JwtTokenProvider;
import com.mypetlog.mypetlogapi.chat.service.MarketChatService;
import com.mypetlog.mypetlogapi.login.security.CustomUserDetailsService;
import com.mypetlog.mypetlogapi.repository.loginRepository.AuthTokenAPIRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.security.Principal;

/**
 * 클라이언트 → 서버 STOMP 프레임 검사.
 * <ul>
 *   <li>CONNECT: Authorization: Bearer 토큰을 HTTP 필터와 같은 기준(서명·만료, 저장된 미폐기 토큰)으로 확인한다.</li>
 *   <li>SUBSCRIBE: 자기 user 큐 또는 자신이 참여한 마켓 방 토픽만 허용한다. 와일드카드 구독은 거부된다.</li>
 *   <li>SEND: 전송은 REST가 정식 경로이므로 모두 거부한다(브로커 목적지로 위조 메시지를 넣지 못하게).</li>
 * </ul>
 * 예외를 던지면 서버가 ERROR 프레임을 보내고 연결을 닫는다.
 */
@Component
@RequiredArgsConstructor
public class MarketChatStompInterceptor implements ChannelInterceptor {
    private final JwtTokenProvider jwt;
    private final AuthTokenAPIRepository tokens;
    private final CustomUserDetailsService userDetails;
    private final MarketChatService chat;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;
        StompCommand command = accessor.getCommand();
        switch (command) {
            case CONNECT, STOMP -> accessor.setUser(authenticate(accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION)));
            case SUBSCRIBE -> authorizeSubscribe(accessor.getUser(), accessor.getDestination());
            case SEND -> throw new MessageDeliveryException("Sending over STOMP is not supported");
            default -> { /* UNSUBSCRIBE, DISCONNECT, ACK 등은 그대로 둔다. */ }
        }
        return message;
    }

    private UsernamePasswordAuthenticationToken authenticate(String header) {
        String token = jwt.resolveBearer(header);
        if (token == null || !jwt.validate(token)) throw new MessageDeliveryException("Unauthorized");
        if (tokens.findByAccessToken(token).filter(t -> !Boolean.TRUE.equals(t.getRevoked())).isEmpty())
            throw new MessageDeliveryException("Unauthorized");
        UserDetails user;
        try {
            user = userDetails.loadUserByUsername(jwt.getSubject(token));
        } catch (UsernameNotFoundException e) {
            throw new MessageDeliveryException("Unauthorized");
        }
        if (!user.isEnabled() || !user.isAccountNonLocked()) throw new MessageDeliveryException("Unauthorized");
        return UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
    }

    private void authorizeSubscribe(Principal user, String destination) {
        if (user == null || destination == null) throw new MessageDeliveryException("Forbidden");
        if (MarketChatRealtime.USER_QUEUE_SUBSCRIPTION.equals(destination)) return;
        if (destination.startsWith(MarketChatRealtime.ROOM_TOPIC_PREFIX)
                && chat.isParticipant(destination.substring(MarketChatRealtime.ROOM_TOPIC_PREFIX.length()), user.getName())) return;
        throw new MessageDeliveryException("Forbidden");
    }
}
