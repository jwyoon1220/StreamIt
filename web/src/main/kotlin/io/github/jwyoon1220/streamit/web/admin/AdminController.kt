package io.github.jwyoon1220.streamit.web.admin

import io.github.jwyoon1220.streamit.web.admin.dto.AdminRegisterRequest
import io.github.jwyoon1220.streamit.web.admin.dto.BreachNotificationRequest
import io.github.jwyoon1220.streamit.web.admin.dto.InviteRequest
import io.github.jwyoon1220.streamit.web.common.ApiResponse
import io.github.jwyoon1220.streamit.web.security.StreamItUserDetails
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/admin")
class AdminController(private val adminService: AdminService) {

    @PostMapping("/invitations")
    fun invite(
        @RequestBody @Valid request: InviteRequest,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Map<String, String>>> {
        adminService.invite(request, principal.userId)
        return ResponseEntity.status(HttpStatus.ACCEPTED)
            .body(ApiResponse.ok(mapOf("message" to "Invitation sent")))
    }

    @PostMapping("/register")
    fun register(
        @RequestBody @Valid request: AdminRegisterRequest
    ): ResponseEntity<ApiResponse<Map<String, String>>> {
        adminService.register(request)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok(mapOf("message" to "Registration complete, pending approval")))
    }

    @org.springframework.web.bind.annotation.GetMapping("/users/pending")
    fun getPendingUsers(
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<List<io.github.jwyoon1220.streamit.web.admin.dto.PendingUserResponse>>> {
        return ResponseEntity.ok(ApiResponse.ok(adminService.getPendingUsers()))
    }

    @PatchMapping("/users/{userId}/approve")
    fun approve(
        @PathVariable userId: String,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Map<String, String>>> {
        adminService.approve(userId, principal.userId)
        return ResponseEntity.ok(ApiResponse.ok(mapOf("message" to "User approved")))
    }

    @PostMapping("/breach-notification")
    fun breachNotification(
        @RequestBody request: BreachNotificationRequest,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Map<String, Any>>> {
        val notified = adminService.notifyBreach(principal.userId, request)
        return ResponseEntity.ok(ApiResponse.ok(mapOf("notified" to notified)))
    }
}
