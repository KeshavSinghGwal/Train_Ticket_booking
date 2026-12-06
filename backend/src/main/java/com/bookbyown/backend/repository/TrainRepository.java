package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.Train;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface TrainRepository extends JpaRepository<Train, Long> {
    Optional<Train> findByNumber(String number);

    @Query("select t from Train t where t.active = true and " +
           "exists (select 1 from TrainStop s where s.train = t and s.station.id = :fromId) and " +
           "exists (select 1 from TrainStop e where e.train = t and e.station.id = :toId)")
    List<Train> findActiveTrainsServingBoth(@Param("fromId") Long fromId, @Param("toId") Long toId);
}
