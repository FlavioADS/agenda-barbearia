package br.com.flavioads.agendabarbearia.repository;

import br.com.flavioads.agendabarbearia.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PendingConfirmationRepository extends JpaRepository<PendingConfirmation, Long> {
    Optional<PendingConfirmation> findFirstByBarberPhoneOrderByIdDesc(String barberPhone);
    void deleteByBarberPhone(String barberPhone);
}
