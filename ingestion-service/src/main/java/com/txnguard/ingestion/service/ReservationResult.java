package com.txnguard.ingestion.service;

public record ReservationResult(ReservationStatus status, String token) {
    public static ReservationResult reserved(String token){
        return new ReservationResult(ReservationStatus.RESERVED, token);
    }
    public static ReservationResult inProgress(){
        return new ReservationResult(ReservationStatus.IN_PROGRESS, null);
    }
    public static ReservationResult completed(){
        return new ReservationResult(ReservationStatus.COMPLETED, null);
    }
}
