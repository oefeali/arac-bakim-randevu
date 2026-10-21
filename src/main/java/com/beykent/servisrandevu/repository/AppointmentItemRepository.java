package com.beykent.servisrandevu.repository;

import com.beykent.servisrandevu.entity.AppointmentItem;
import com.beykent.servisrandevu.enums.ItemStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppointmentItemRepository extends JpaRepository<AppointmentItem, Long> {

    List<AppointmentItem> findByAppointmentIdOrderById(Long appointmentId);

    boolean existsByAppointmentIdAndStatus(Long appointmentId, ItemStatus status);
}
