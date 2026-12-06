package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.Station;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface StationRepository extends JpaRepository<Station, Long> {
    Optional<Station> findByCodeIgnoreCase(String code);
    List<Station> findByNameContainingIgnoreCaseOrCityContainingIgnoreCaseOrCodeContainingIgnoreCase(
            String name, String city, String code);
    List<Station> findTop8ByOrderByIdAsc();
}
