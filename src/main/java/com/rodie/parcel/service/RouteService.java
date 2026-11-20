package com.rodie.parcel.service;

import com.rodie.parcel.dto.CreateRouteRequest;
import com.rodie.parcel.dto.RouteResponse;
import com.rodie.parcel.entity.Role;
import com.rodie.parcel.entity.Route;
import com.rodie.parcel.entity.User;
import com.rodie.parcel.repo.RoleRepository;
import com.rodie.parcel.repo.RouteRepository;
import com.rodie.parcel.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RouteService {

    private final RouteRepository routeRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final Random random = new Random();

    @Transactional
    public RouteResponse createRoute(CreateRouteRequest request, String username) {
        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        // Auto-assign TRAVELER role if they don't have it
        boolean hasTravelerRole = traveler.getRoles().stream()
                .anyMatch(role -> role.getName().equalsIgnoreCase("TRAVELER"));
        if (!hasTravelerRole) {
            Role travelerRole = roleRepository.findByName("TRAVELER")
                    .orElseGet(() -> roleRepository.save(Role.builder().name("TRAVELER").build()));
            traveler.getRoles().add(travelerRole);
            userRepository.save(traveler);
            log.info("Assigned TRAVELER role to user {}", traveler.getEmail());
        }

        LocalDate travelDate = LocalDate.parse(request.getTravelDate());
        String dateStr = travelDate.format(DateTimeFormatter.ofPattern("yyyyMMdd"));

        // Generate unique route ID
        String routeId = "TRV" + dateStr + String.format("%04d", random.nextInt(10000));
        while (routeRepository.findByRouteId(routeId).isPresent()) {
            routeId = "TRV" + dateStr + String.format("%04d", random.nextInt(10000));
        }

        Route route = Route.builder()
                .routeId(routeId)
                .traveler(traveler)
                .fromRegion(request.getFromRegion())
                .toRegion(request.getToRegion())
                .travelDate(travelDate)
                .availableWeight(request.getAvailableWeight())
                .status("ACTIVE")
                .build();

        routeRepository.save(route);

        return mapToResponse(route);
    }

    @Transactional(readOnly = true)
    public List<RouteResponse> getMyRoutes(String username) {
        User traveler = userRepository.findByEmail(username)
                .orElseGet(() -> userRepository.findByMobile(username)
                .orElseThrow(() -> new IllegalArgumentException("Traveler not found")));

        return routeRepository.findByTraveler(traveler).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    public RouteResponse mapToResponse(Route route) {
        return RouteResponse.builder()
                .routeId(route.getRouteId())
                .travelerId(route.getTraveler().getId())
                .fromRegion(route.getFromRegion())
                .toRegion(route.getToRegion())
                .travelDate(route.getTravelDate().toString())
                .availableWeight(route.getAvailableWeight())
                .status(route.getStatus())
                .createdAt(route.getCreatedAt().toString())
                .build();
    }
}
