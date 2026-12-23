package br.com.unifametro.cearabank.contas.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import br.com.unifametro.cearabank.contas.model.Conta;

/**
 * Interface Repository para operações de CRUD da entidade Conta, usando String (Username/ID) como chave primária.
 */
@Repository
public interface ContaRepository extends JpaRepository<Conta, String> {
    // A chave primária é String, então herdamos findById(String id).

    boolean existsByCpfTitular(String cpfTitular);
    Optional<Conta> findByUsuarioId(String usuarioId);

    Optional<Conta> findByNumeroConta(String numeroConta);

    Optional<Conta> findByChavePix(String chavePix);
    
}
