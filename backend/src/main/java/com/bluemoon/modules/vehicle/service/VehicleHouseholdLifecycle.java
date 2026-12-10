package com.bluemoon.modules.vehicle.service;

import com.bluemoon.common.exception.BusinessException;
import com.bluemoon.modules.vehicle.entity.*;
import com.bluemoon.modules.vehicle.repository.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
public class VehicleHouseholdLifecycle {
    private final VehicleRepository vehicles;
    private final ParkingRegistrationRepository registrations;
    private final jakarta.persistence.EntityManager entities;
    public VehicleHouseholdLifecycle(VehicleRepository vehicles, ParkingRegistrationRepository registrations, jakarta.persistence.EntityManager entities) {
        this.vehicles=vehicles; this.registrations=registrations;
        this.entities=entities;
    }
    /** Caller already holds the household lock. Never changes ownership or issued financial records. */
    @Transactional(propagation=Propagation.MANDATORY)
    public void endParking(Long householdId, LocalDate moveOutDate) {
        var active=new ArrayList<ParkingRegistration>();
        for (var vehicle:vehicles.findHouseholdVehiclesForUpdate(householdId)) {
            for (var registration:registrations.findActiveForVehicleForUpdate(vehicle.getId(),householdId)) {
                entities.refresh(registration,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                if (registration.getStatus()!=ParkingStatus.ACTIVE) continue;
                if (registration.getStartDate().isAfter(moveOutDate))
                    throw new BusinessException(HttpStatus.CONFLICT,"MOVE_OUT_BEFORE_PARKING",
                        "Ngày chuyển đi không được trước ngày bắt đầu gửi xe "+registration.getLicensePlate(),
                        Map.of("moveOutDate","Có phương tiện bắt đầu gửi sau ngày chuyển đi đã chọn"));
                active.add(registration);
            }
        }
        active.forEach(p -> p.end(moveOutDate));
    }
}
