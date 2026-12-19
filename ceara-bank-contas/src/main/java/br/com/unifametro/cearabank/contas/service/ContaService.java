package br.com.unifametro.cearabank.contas.service;

import br.com.unifametro.cearabank.contas.dto.MovimentacaoRequestDTO;
import br.com.unifametro.cearabank.contas.dto.SaldoResponseDTO;
import br.com.unifametro.cearabank.contas.model.Conta;
import br.com.unifametro.cearabank.contas.model.IdempotenciaRegistro;
import br.com.unifametro.cearabank.contas.repository.ContaRepository;
import br.com.unifametro.cearabank.contas.repository.IdempotenciaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class ContaService {

    private static final Logger log = LoggerFactory.getLogger(ContaService.class);

    private final ContaRepository repository;
    private final IdempotenciaRepository idempotenciaRepository;

    public ContaService(ContaRepository repository, IdempotenciaRepository idempotenciaRepository) {
        this.repository = repository;
        this.idempotenciaRepository = idempotenciaRepository;
    }

    public SaldoResponseDTO consultarSaldo(String contaId) {
        Conta conta = repository.findById(contaId)
                .orElseThrow(() -> new IllegalArgumentException("Conta não encontrada."));
        return new SaldoResponseDTO(conta.getSaldo(), conta.getNomeTitular());
    }

    @Transactional
    public void processarDebito(String idempotencyKey, MovimentacaoRequestDTO request) {
        executarMovimentacao(idempotencyKey, request, Operacao.DEBITO);
    }

    @Transactional
    public void processarCredito(String idempotencyKey, MovimentacaoRequestDTO request) {
        executarMovimentacao(idempotencyKey, request, Operacao.CREDITO);
    }

    @Transactional
    public void processarEstorno(String idempotencyKey, MovimentacaoRequestDTO request) {
        executarMovimentacao(idempotencyKey, request, Operacao.CREDITO);
    }

    private void executarMovimentacao(String idempotencyKey, MovimentacaoRequestDTO request, Operacao operacao) {
        validarMovimentacao(idempotencyKey, request);

        if (idempotenciaRepository.existsById(idempotencyKey)) {
            log.info("event=idempotent_hit op={} key={}", operacao, idempotencyKey);
            return;
        }

        Conta conta = repository.findById(request.getContaOrigem())
                .orElseThrow(() -> new IllegalArgumentException("Conta não encontrada."));

        BigDecimal valor = request.getValor();
        BigDecimal novoSaldo;

        if (operacao == Operacao.DEBITO) {
            if (conta.getSaldo().compareTo(valor) < 0) {
                throw new IllegalArgumentException("Saldo insuficiente para o débito.");
            }
            novoSaldo = conta.getSaldo().subtract(valor);
        } else {
            novoSaldo = conta.getSaldo().add(valor);
        }

        conta.setSaldo(novoSaldo);
        repository.save(conta);

        idempotenciaRepository.save(
                new IdempotenciaRegistro(idempotencyKey, conta.getId(), valor)
        );

        log.info("event=movimentacao_ok op={} acc={} valor={} key={}",
                operacao, conta.getId(), valor, idempotencyKey);
    }

    private void validarMovimentacao(String idempotencyKey, MovimentacaoRequestDTO request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key é obrigatória.");
        }
        if (request == null || request.getContaOrigem() == null || request.getContaOrigem().isBlank()) {
            throw new IllegalArgumentException("Conta é obrigatória.");
        }
        if (request.getValor() == null || request.getValor().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valor da movimentação deve ser maior que zero.");
        }
    }

    @Transactional
    public void criarContaTeste(String id, BigDecimal saldoInicial) {
        if (repository.existsById(id)) {
            return;
        }

        Conta conta = new Conta();
        conta.setId(id);
        conta.setSaldo(saldoInicial);
        conta.setNomeTitular("Aluno Teste " + id);
        conta.setCpfTitular("00000000000");
        repository.save(conta);
    }

    private enum Operacao {
        DEBITO,
        CREDITO
    }
}