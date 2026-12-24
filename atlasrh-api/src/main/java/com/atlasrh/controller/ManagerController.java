package com.atlasrh.controller;

import com.atlasrh.dto.request.LeaveDecisionRequestDTO;
import com.atlasrh.dto.response.LeaveRequestResponseDTO;

import com.atlasrh.service.ManagerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/manager")
@RequiredArgsConstructor
@Tag(name = "Manager", description = "Validation et gestion des demandes de congé de l'équipe")
public class ManagerController {

    private final ManagerService managerService;

    @GetMapping("/pending-requests")
    public ResponseEntity<List<LeaveRequestResponseDTO>> getPendingRequests(Authentication authentication) {
        return ResponseEntity.ok(managerService.getPendingRequestsByManager(authentication.getName()));
    }

    @PatchMapping("/leave-requests/{requestId}/decision")
    public ResponseEntity<LeaveRequestResponseDTO> makeDecision(
            @PathVariable Long requestId,
            Authentication authentication,
            @Valid @RequestBody LeaveDecisionRequestDTO dto
    ) {
        return ResponseEntity.ok(managerService.processLeaveDecision(requestId, authentication.getName(), dto));
    }
}