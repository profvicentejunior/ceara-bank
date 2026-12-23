package br.com.unifametro.cearabank.contas.service;

import java.math.BigDecimal;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import br.com.unifametro.cearabank.contas.dto.ContaRequestDTO;
import br.com.unifametro.cearabank.contas.dto.ContaResponseDTO;
import br.com.unifametro.cearabank.contas.dto.MovimentacaoRequestDTO;
import br.com.unifametro.cearabank.contas.dto.SaldoResponseDTO;
import br.com.unifametro.cearabank.contas.enums.Operacao;
import br.com.unifametro.cearabank.contas.model.Conta;
import br.com.unifametro.cearabank.contas.model.IdempotenciaRegistro;
import br.com.unifametro.cearabank.contas.repository.ContaRepository;
import br.com.unifametro.cearabank.contas.repository.IdempotenciaRepository;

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
       String chaveConta = (contaId != null) ? contaId.trim() : "";
        Conta conta = repository.findById(chaveConta)
                                .or(() -> repository.findByNumeroConta(chaveConta))
                                .or(() -> repository.findByChavePix(chaveConta))
                                .orElseThrow(() -> new IllegalArgumentException("Conta de origem não encontrada."));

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
        executarMovimentacao(idempotencyKey, request, Operacao.ESTORNO);
    }

    private void executarMovimentacao(String idempotencyKey, MovimentacaoRequestDTO request, Operacao operacao) {
        validarMovimentacao(idempotencyKey, request);

        if (idempotenciaRepository.existsById(idempotencyKey)) {
            log.info("event=idempotent_hit op={} key={}", operacao, idempotencyKey);
            return;
        }

        String chaveConta = request.getContaOrigem().trim();
        Conta conta = repository.findById(chaveConta)
                                .or(() -> repository.findByNumeroConta(chaveConta))
                                .or(() -> repository.findByChavePix(chaveConta))
                                .orElseThrow(() -> new IllegalArgumentException("Conta de origem não encontrada."));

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
    public ContaResponseDTO criarConta(String idempotencyKey, ContaRequestDTO dto) {
        String usuarioLogado = obterUsuarioLogado();
        String cpfLimpo = dto.cpf().replaceAll("\\D", "");

        if (idempotencyKey != null && !idempotencyKey.isBlank() && idempotenciaRepository.existsById(idempotencyKey)) {
            return buscarMinhaConta();
        }

        if (repository.existsByCpfTitular(cpfLimpo)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe conta para este CPF.");
        }

        String id = UUID.randomUUID().toString();

        Conta conta = new Conta();
        conta.setId(id);
        conta.setUsuarioId(usuarioLogado);
        conta.setNomeTitular(dto.nomeCompleto().trim());
        conta.setCpfTitular(cpfLimpo);
        conta.setTipoConta(dto.tipoConta());
        conta.setEmail(dto.email() != null ? dto.email().trim() : null);
        conta.setTelefone(dto.telefone() != null ? dto.telefone().replaceAll("\\D", "") : null);
        conta.setChavePix(dto.chavePix() != null && !dto.chavePix().isBlank() ? dto.chavePix().trim() : null);
        conta.setAgencia("0001");
        conta.setNumeroConta(gerarNumeroConta());
        conta.setSaldo(BigDecimal.ZERO);

        Conta salva = repository.save(conta);

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            idempotenciaRepository.save(new IdempotenciaRegistro(idempotencyKey, salva.getId(), BigDecimal.ZERO));
        }

        return toResponseDTO(salva);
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

    @Transactional(readOnly = true)
    public ContaResponseDTO buscarMinhaConta() {
        String usuarioLogado = obterUsuarioLogado();
        Conta conta = repository.findByUsuarioId(usuarioLogado)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conta não encontrada."));
        return toResponseDTO(conta);
    }

    private String obterUsuarioLogado() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated() || authentication.getName() == null
                || "anonymousUser".equals(authentication.getName())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário não autenticado.");
        }
        return authentication.getName();
    }

    private String gerarNumeroConta() {
        int numero = (int) (Math.random() * 900000) + 100000;
        int digito = (int) (Math.random() * 10);
        return numero + "-" + digito;
    }

    private ContaResponseDTO toResponseDTO(Conta conta) {
        return new ContaResponseDTO(
                UUID.fromString(conta.getId()),
                conta.getAgencia(),
                conta.getNumeroConta(),
                conta.getSaldo(),
                conta.getNomeTitular(),
                conta.getCpfTitular(),
                conta.getTipoConta(),
                conta.getEmail(),
                conta.getTelefone(),
                conta.getChavePix()
        );
    }
}