package com.moviemagic.api.repository;

import com.moviemagic.api.entity.SnackCategoryEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SnackCategoryRepository extends JpaRepository<SnackCategoryEntity, String> {

  List<SnackCategoryEntity> findAllByOrderByDisplayOrderAsc();
}
