package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface AusgabeVorschlagJpaRepository extends JpaRepository<AusgabeVorschlagEntity, String> {

    boolean existsByContentHash(String contentHash);

    List<AusgabeVorschlagEntity> findByStatusOrderByImportiertAm(AusgabeVorschlagStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from AusgabeVorschlagEntity v where v.id = :id")
    Optional<AusgabeVorschlagEntity> findByIdForUpdate(@Param("id") String id);

    @Query("""
            select v.id from AusgabeVorschlagEntity v
            where v.status = AusgabeVorschlagStatus.OFFEN
              and (exists (select 1 from AusgabeEntity a
                           where a.datum = v.datum
                             and a.betrag = v.betrag
                             and lower(trim(a.empfaenger)) = lower(trim(v.empfaenger)))
                or exists (select 1 from AusgabeVorschlagEntity w
                           where w.id <> v.id
                             and w.status = AusgabeVorschlagStatus.OFFEN
                             and w.datum = v.datum
                             and w.betrag = v.betrag
                             and lower(trim(w.empfaenger)) = lower(trim(v.empfaenger))))
            """)
    Set<String> findMoeglicheDuplikate();
}
