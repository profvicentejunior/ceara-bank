package br.com.unifametro.cearabank.contas.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.unifametro.cearabank.contas.model.IdempotenciaRegistro;

public interface IdempotenciaRepository extends JpaRepository<IdempotenciaRegistro, String> {
}