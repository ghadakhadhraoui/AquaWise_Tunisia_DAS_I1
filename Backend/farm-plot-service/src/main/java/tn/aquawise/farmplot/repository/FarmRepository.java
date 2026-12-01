
package tn.aquawise.farmplot.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.aquawise.farmplot.entity.Farm;

public interface FarmRepository extends JpaRepository<Farm, Long> {
}
