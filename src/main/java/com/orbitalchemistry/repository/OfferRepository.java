package com.orbitalchemistry.repository;

import com.orbitalchemistry.model.Offer;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface OfferRepository extends JpaRepository<Offer, Long> {
    List<Offer> findAllByOrderByIdDesc();

    @Query("""
            select o from Offer o
            where o.active = true
              and (o.startsAt is null or o.startsAt <= :today)
              and (o.endsAt is null or o.endsAt >= :today)
            order by o.id desc""")
    List<Offer> findActive(@Param("today") LocalDate today, Pageable pageable);
}
