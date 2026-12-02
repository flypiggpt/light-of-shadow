package org.yan.lightofshadowbackend.assistant;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.yan.lightofshadowbackend.common.ApiResponse;
import org.yan.lightofshadowbackend.shop.service.ShopAuthSupport;
import org.yan.lightofshadowbackend.shoppingguide.client.AgentGatewayClient.AgentUnavailableException;

@RestController
@RequestMapping("/api/assistant/sessions")
public class HomeAssistantController {
    private final ShopAuthSupport auth;
    private final HomeAssistantService service;

    public HomeAssistantController(ShopAuthSupport auth, HomeAssistantService service) {
        this.auth = auth;
        this.service = service;
    }

    @GetMapping("/current")
    public ApiResponse<?> current(@RequestHeader(value="Authorization", required=false) String token) {
        return ApiResponse.success(Map.of("sessionId", service.session(auth.resolveUserId(token), false)));
    }

    @PostMapping
    public ApiResponse<?> create(@RequestHeader(value="Authorization", required=false) String token) {
        return ApiResponse.success(Map.of("sessionId", service.session(auth.resolveUserId(token), true)));
    }

    @GetMapping("/{id}/messages")
    public ApiResponse<?> messages(@RequestHeader(value="Authorization", required=false) String token,
            @PathVariable String id, @RequestParam(defaultValue="9223372036854775807") long before,
            @RequestParam(defaultValue="20") int size) {
        return ApiResponse.success(service.messages(auth.resolveUserId(token), id, before, size));
    }

    public record Input(String clientTurnId, String text, String imageBase64, String sceneId) {}

    @PostMapping("/{id}/turns")
    public ApiResponse<?> send(@RequestHeader(value="Authorization", required=false) String token,
            @PathVariable String id, @RequestBody Input input) {
        return ApiResponse.success(service.send(auth.resolveUserId(token),id,input.clientTurnId(),input.text(),input.imageBase64(),input.sceneId()));
    }

    @ExceptionHandler(AgentUnavailableException.class)
    public ResponseEntity<ApiResponse<Void>> unavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ApiResponse<>(503, "首页助手暂时不可用", null));
    }
}
