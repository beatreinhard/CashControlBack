package ch.reinhard.cashcontrol.modules.finanzen.adapter.out.persistence.ausgabevorschlag;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AusgabeVorschlagJpaRepository extends JpaRepository<AusgabeVorschlagEntity, String> {

    boolean existsByContentHash(String contentHash);

    List<AusgabeVorschlagEntity> findByStatusOrderByImportiertAm(AusgabeVorschlagStatus status);
}
