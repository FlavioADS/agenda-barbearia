package br.com.flavioads.agendabarbearia.repository;

import br.com.flavioads.agendabarbearia.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ServiceRepository extends JpaRepository<ServiceOffering, Long> {
    Optional<ServiceOffering> findByNameIgnoreCase(String name);
    List<ServiceOffering> findByActiveTrueOrderByNameAsc();
}
