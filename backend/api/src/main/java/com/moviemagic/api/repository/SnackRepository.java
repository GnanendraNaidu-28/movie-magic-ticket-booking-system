package com.moviemagic.api.repository;

import com.moviemagic.api.entity.SnackEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SnackRepository extends JpaRepository<SnackEntity, String> {

  List<SnackEntity> findAllByOrderByDisplayOrderAsc();

  List<SnackEntity> findByCategoryIdOrderByDisplayOrderAsc(String categoryId);
}
