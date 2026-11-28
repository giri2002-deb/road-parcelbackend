package com.rodie.parcel.util;

import com.rodie.parcel.dto.GeoPointDto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Geolocation math utilities for Haversine distance, bounding boxes, and point-to-polyline projection.
 */
public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double KM_PER_DEG_LAT = 110.574;
    private static final double KM_PER_DEG_LNG_EQUATOR = 111.320;

    private GeoUtils() {
    }

    public static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    public static double roundTwoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    public static double[] cumulativeDistancesKm(List<GeoPointDto> polyline) {
        if (polyline == null || polyline.isEmpty()) {
            return new double[0];
        }
        double[] cumulative = new double[polyline.size()];
        cumulative[0] = 0.0;
        for (int i = 1; i < polyline.size(); i++) {
            GeoPointDto prev = polyline.get(i - 1);
            GeoPointDto curr = polyline.get(i);
            cumulative[i] = cumulative[i - 1]
                    + haversineKm(prev.getLat(), prev.getLng(), curr.getLat(), curr.getLng());
        }
        return cumulative;
    }

    public static PolylineProjection projectPointOntoPolyline(
            double lat,
            double lng,
            List<GeoPointDto> polyline,
            double[] cumulativeDistances) {
        if (polyline == null || polyline.isEmpty()) {
            return new PolylineProjection(Double.MAX_VALUE, 0.0, 0, null);
        }
        if (polyline.size() == 1) {
            GeoPointDto only = polyline.get(0);
            double dist = haversineKm(lat, lng, only.getLat(), only.getLng());
            return new PolylineProjection(dist, 0.0, 0, only);
        }

        double bestDistKm = Double.MAX_VALUE;
        double bestProgressKm = 0.0;
        int bestSegment = 0;
        GeoPointDto bestPoint = polyline.get(0);

        for (int i = 0; i < polyline.size() - 1; i++) {
            GeoPointDto a = polyline.get(i);
            GeoPointDto b = polyline.get(i + 1);

            double refLatRad = Math.toRadians((a.getLat() + b.getLat()) / 2.0);
            double kx = KM_PER_DEG_LNG_EQUATOR * Math.max(0.1, Math.cos(refLatRad));
            double ky = KM_PER_DEG_LAT;

            double ax = a.getLng() * kx;
            double ay = a.getLat() * ky;
            double bx = b.getLng() * kx;
            double by = b.getLat() * ky;
            double qx = lng * kx;
            double qy = lat * ky;

            double dx = bx - ax;
            double dy = by - ay;
            double lenSq = dx * dx + dy * dy;
            double t = 0.0;
            if (lenSq > 1e-12) {
                t = ((qx - ax) * dx + (qy - ay) * dy) / lenSq;
                t = Math.max(0.0, Math.min(1.0, t));
            }

            double projLat = a.getLat() + t * (b.getLat() - a.getLat());
            double projLng = a.getLng() + t * (b.getLng() - a.getLng());
            double dist = haversineKm(lat, lng, projLat, projLng);

            if (dist < bestDistKm) {
                bestDistKm = dist;
                double segLen = (cumulativeDistances != null && cumulativeDistances.length > i + 1)
                        ? (cumulativeDistances[i + 1] - cumulativeDistances[i])
                        : haversineKm(a.getLat(), a.getLng(), b.getLat(), b.getLng());
                double baseProgress = (cumulativeDistances != null && cumulativeDistances.length > i)
                        ? cumulativeDistances[i]
                        : 0.0;
                bestProgressKm = baseProgress + t * segLen;
                bestSegment = i;
                bestPoint = new GeoPointDto(projLat, projLng);
            }
        }

        return new PolylineProjection(bestDistKm, bestProgressKm, bestSegment, bestPoint);
    }

    public static BoundingBox boundingBoxForPolyline(List<GeoPointDto> polyline, double paddingKm) {
        double minLat = Double.MAX_VALUE;
        double maxLat = -Double.MAX_VALUE;
        double minLng = Double.MAX_VALUE;
        double maxLng = -Double.MAX_VALUE;

        for (GeoPointDto pt : polyline) {
            if (pt.getLat() == null || pt.getLng() == null) {
                continue;
            }
            minLat = Math.min(minLat, pt.getLat());
            maxLat = Math.max(maxLat, pt.getLat());
            minLng = Math.min(minLng, pt.getLng());
            maxLng = Math.max(maxLng, pt.getLng());
        }

        double midLat = (minLat + maxLat) / 2.0;
        double latPad = paddingKm / KM_PER_DEG_LAT;
        double lngPad = paddingKm / (KM_PER_DEG_LNG_EQUATOR * Math.max(0.1, Math.cos(Math.toRadians(midLat))));

        return new BoundingBox(minLat - latPad, maxLat + latPad, minLng - lngPad, maxLng + lngPad);
    }

    public static BoundingBox boundingBoxForPoint(double lat, double lng, double radiusKm) {
        double latPad = radiusKm / KM_PER_DEG_LAT;
        double lngPad = radiusKm / (KM_PER_DEG_LNG_EQUATOR * Math.max(0.1, Math.cos(Math.toRadians(lat))));
        return new BoundingBox(lat - latPad, lat + latPad, lng - lngPad, lng + lngPad);
    }

    public static List<GeoPointDto> interpolateGeodesicPolyline(
            double fromLat,
            double fromLng,
            double toLat,
            double toLng,
            double stepKm) {
        double totalDist = haversineKm(fromLat, fromLng, toLat, toLng);
        int segments = Math.max(1, Math.min(200, (int) Math.ceil(totalDist / Math.max(0.5, stepKm))));
        List<GeoPointDto> points = new ArrayList<>(segments + 1);
        for (int i = 0; i <= segments; i++) {
            double frac = (double) i / segments;
            points.add(new GeoPointDto(
                    fromLat + frac * (toLat - fromLat),
                    fromLng + frac * (toLng - fromLng)
            ));
        }
        return points;
    }

    public record PolylineProjection(
            double distanceFromRouteKm,
            double routeProgressKm,
            int nearestSegmentIndex,
            GeoPointDto closestPoint) {
    }

    public record BoundingBox(double minLat, double maxLat, double minLng, double maxLng) {
    }
}
