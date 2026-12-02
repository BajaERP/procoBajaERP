package com.procobajaerp.backend.financeiro.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.procobajaerp.backend.financeiro.domain.EventoFinanceiroRef;

public interface EventoFinanceiroRepository extends JpaRepository<EventoFinanceiroRef, Long> {
}
