package com.puplopez.clms.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.puplopez.clms.model.LabSchedule;

public interface LabScheduleRepository extends JpaRepository<LabSchedule, Integer> {
    List<LabSchedule> findAllByOrderByDayOfWeekAscStartTimeAsc();
    List<LabSchedule> findByLaboratoryLabIdOrderByDayOfWeekAscStartTimeAsc(Integer labId);
}