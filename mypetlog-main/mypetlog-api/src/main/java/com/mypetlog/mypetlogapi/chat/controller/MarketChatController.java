package com.mypetlog.mypetlogapi.chat.controller;

import com.mypetlog.common.core.api.ApiResponse;
import com.mypetlog.common.core.api.PageResponse;
import com.mypetlog.mypetlogapi.chat.dto.MarketChatDTO.*;
import com.mypetlog.mypetlogapi.chat.service.MarketChatService;
import com.mypetlog.mypetlogapi.market.security.MarketAccess;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat/market")
@RequiredArgsConstructor
@Tag(name = "Market Chat API", description = "중고거래 1:1 채팅 API")
public class MarketChatController {
    private final MarketAccess access;
    private final MarketChatService chat;

    @Operation(summary = "채팅방 열기", description = "구매자가 상품 판매자와의 채팅방을 엽니다. 이미 있으면 기존 방을 돌려줍니다.")
    @PostMapping("/products/{productId}/room")
    public ResponseEntity<ApiResponse<RoomDTO>> open(@PathVariable Long productId, Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(chat.openRoom(productId, access.user(authentication))));
    }

    @Operation(summary = "내 채팅방 목록", description = "마지막 활동 최신순. page는 1부터 시작합니다.")
    @GetMapping("/rooms")
    public ResponseEntity<ApiResponse<PageResponse<RoomDTO>>> rooms(
            @RequestParam(required = false) Integer page, @RequestParam(required = false) Integer size,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(chat.myRooms(access.user(authentication), page, size)));
    }

    @Operation(summary = "채팅방 단건 조회")
    @GetMapping("/rooms/{roomCode}")
    public ResponseEntity<ApiResponse<RoomDTO>> room(@PathVariable String roomCode, Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(chat.getRoom(roomCode, access.user(authentication))));
    }

    @Operation(summary = "메시지 조회", description = "before: 그 이전 메시지, after: 그 이후 메시지(재접속 보충). 둘 다 없으면 최신부터.")
    @GetMapping("/rooms/{roomCode}/messages")
    public ResponseEntity<ApiResponse<MessageSlice>> messages(
            @PathVariable String roomCode,
            @RequestParam(required = false) Long before, @RequestParam(required = false) Long after,
            @RequestParam(required = false) Integer size, Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(chat.messages(roomCode, access.user(authentication), before, after, size)));
    }

    @Operation(summary = "메시지 보내기", description = "같은 clientMessageId로 다시 보내면 기존 메시지를 돌려줍니다.")
    @PostMapping("/rooms/{roomCode}/messages")
    public ResponseEntity<ApiResponse<MessageDTO>> send(@PathVariable String roomCode, @RequestBody SendMessageRequest request,
                                                        Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(chat.send(roomCode, access.user(authentication), request)));
    }

    @Operation(summary = "읽음 처리", description = "상대가 보낸 안 읽은 메시지를 모두 읽음 처리합니다.")
    @PostMapping("/rooms/{roomCode}/read")
    public ResponseEntity<ApiResponse<ReadResult>> read(@PathVariable String roomCode, Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(chat.markRead(roomCode, access.user(authentication))));
    }
}
