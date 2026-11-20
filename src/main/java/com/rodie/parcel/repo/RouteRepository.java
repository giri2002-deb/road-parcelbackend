package com.rodie.parcel.repo;

import com.rodie.parcel.entity.Route;
import com.rodie.parcel.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RouteRepository extends JpaRepository<Route, Long> {
    Optional<Route> findByRouteId(String routeId);
    List<Route> findByTraveler(User traveler);

    @Query("SELECT r FROM Route r WHERE r.fromRegion = :fromRegion AND r.toRegion = :toRegion AND r.status = 'ACTIVE'")
    List<Route> findMatchingRoutes(@Param("fromRegion") String fromRegion, @Param("toRegion") String toRegion);
}
