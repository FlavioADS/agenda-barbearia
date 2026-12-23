package br.com.flavioads.agendabarbearia.repository;

import br.com.flavioads.agendabarbearia.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByStatusAndStartAtBetweenOrderByStartAtAsc(
            Appointment.Status status, LocalDateTime from, LocalDateTime to);
    List<Appointment> findByStatusOrderByCreatedAtDesc(Appointment.Status status);
    /** Agendamentos confirmados que se sobrepõem ao intervalo [start, end). */
    @Query("select a from Appointment a where a.status = :status and a.startAt < :end and a.endAt > :start order by a.startAt")
    List<Appointment> findOverlapping(@Param("status") Appointment.Status status,
                                      @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
}
