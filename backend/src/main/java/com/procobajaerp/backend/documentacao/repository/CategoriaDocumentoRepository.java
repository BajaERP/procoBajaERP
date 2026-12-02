package com.procobajaerp.backend.documentacao.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.documentacao.domain.CategoriaDocumento;

public interface CategoriaDocumentoRepository extends JpaRepository<CategoriaDocumento, Long> {

    List<CategoriaDocumento> findAllByOrderByNomeAsc();

    Optional<CategoriaDocumento> findByNomeIgnoreCase(String nome);
}
