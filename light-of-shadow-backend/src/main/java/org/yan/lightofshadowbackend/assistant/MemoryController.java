package org.yan.lightofshadowbackend.assistant;

import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.yan.lightofshadowbackend.common.ApiResponse;
import org.yan.lightofshadowbackend.shop.service.ShopAuthSupport;

@RestController
@RequestMapping("/api/me/memories")
public record MemoryController(ShopAuthSupport auth, UserMemory memory) {
    @GetMapping public ApiResponse<?> list(@RequestHeader(value="Authorization",required=false) String token) {
        return ApiResponse.success(Map.of("items",memory.list(auth.resolveUserId(token))));
    }
    @PutMapping public ApiResponse<?> save(@RequestHeader(value="Authorization",required=false) String token,@RequestBody UserMemory.Item item) {
        memory.save(auth.resolveUserId(token),item);
        return ApiResponse.success(Map.of());
    }
    @DeleteMapping public ApiResponse<?> delete(@RequestHeader(value="Authorization",required=false) String token,@RequestParam String name) {
        return ApiResponse.success(Map.of("deleted",memory.forget(auth.resolveUserId(token),name)));
    }
}
