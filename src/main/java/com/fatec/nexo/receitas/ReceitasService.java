package com.fatec.nexo.receitas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.fatec.nexo.despesas.DespesasModel;
import com.fatec.nexo.receitas.exceptions.ReceitasNotFoundException;
import com.fatec.nexo.saldo.SaldoService;
import com.fatec.nexo.usuario.UsuarioModel;

/**
 * Serviço responsável pelo gerenciamento de receitas
 * @author Otto Fidelis
 * @since 1.0
 * @version 1.2
 */
@Service
public class ReceitasService {
    /**
     * Repositório de receitas injetado no serviço
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    private final ReceitasRepository receitasRepository;

    /**
     * Serviço de saldo injetado no serviço de receitas
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    private final SaldoService saldoService;

    /**
     * Construtor do serviço de receitas
     * @param receitasRepository Repositório de receitas a ser injetado
     * @param saldoService Serviço de saldo a ser injetado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public ReceitasService(ReceitasRepository receitasRepository, SaldoService saldoService) {
        this.receitasRepository = receitasRepository;
        this.saldoService = saldoService;
    }

    /**
     * Cria uma nova receita no sistema
     * @param receita O objeto receita a ser criado
     * @return A receita criada com o ID gerado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public ReceitasModel create(ReceitasModel receita) {
        receita.setQuantia(receita.getQuantia(), receita.getTaxa());
        saldoService.create(receita.getUsuario(), receita);
        return receitasRepository.save(receita);
    }

    /**
     * Cria receita validando dupla autorização (usuário autenticado e dono da categoria).
     */
    public ReceitasModel create(ReceitasModel receita, UsuarioModel usuarioAutenticado) {
        if (receita.getUsuario() == null || usuarioAutenticado == null
                || !usuarioAutenticado.getEmail().equals(receita.getUsuario().getEmail())) {
            throw new SecurityException("Acesso negado! Usuário autenticado não confere com a receita.");
        }
        if (receita.getCategoria() == null || receita.getCategoria().getSaldo() == null
                || receita.getCategoria().getSaldo().getUsuario() == null
                || !usuarioAutenticado.getEmail().equals(receita.getCategoria().getSaldo().getUsuario().getEmail())) {
            throw new SecurityException("Acesso negado! Categoria não pertence ao usuário autenticado.");
        }
        return create(receita);
    }

    /**
     * Retorna todas as receitas cadastradas no sistema
     * @return Lista de todas as receitas
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public List<ReceitasModel> findAll() {
        return receitasRepository.findAll();
    }

    /**
     * Busca receitas associadas a um usuário específico
     * @param usuario Usuário cujas receitas serão buscadas
     * @return Lista de receitas do usuário especificado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public List<ReceitasModel> findByUsuario(UsuarioModel usuario) {
        return receitasRepository.findByUsuario(usuario);
    }

    /**
     * Busca receitas associadas ao email de um usuário específico
     * @param email Email do usuário cujas receitas serão buscadas
     * @return Lista de receitas do usuário especificado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public List<ReceitasModel> findByUsuario(String email) {
        return receitasRepository.findByUsuarioEmail(email);
    }

    /**
     * Busca receitas por descrição (contém, case-insensitive) para o usuário informado
     */
    public List<ReceitasModel> findByDescricaoForUsuario(String descricao, UsuarioModel usuario) {
        return receitasRepository.findByDescricaoContainingIgnoreCaseAndUsuarioEmail(descricao, usuario.getEmail());
    }

    /**
     * Busca uma receita pelo ID
     * @param id O ID da receita a ser buscada
     * @param usuario O usuário que está solicitando a receita
     * @return A receita encontrada
     * @throws ReceitasNotFoundException se não encontrar a receita com o ID especificado
     * @throws SecurityException se o usuário não tiver permissão para acessar a receita, ou seja, se a receita não pertencer ao usuário
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.1
     */
    public ReceitasModel findById(Integer id, UsuarioModel usuario) {
            if(receitasRepository.findById(id).isPresent()){
                if(receitasRepository.findById(id).get().getUsuario().getEmail().equals(usuario.getEmail())) return receitasRepository.findById(id).get();
                else throw new SecurityException("Acesso negado para a receita com id " + id);
            }
            else throw new ReceitasNotFoundException(id);
    }

    /**
     * Atualiza os dados de uma receita existente
     * @param id O ID da receita a ser atualizada
     * @param receita O objeto com os novos dados da receita
     * @param usuario O usuário que está solicitando a atualização
     * @param taxa Taxa de juros ou desconto a ser aplicada à receita
     * @return A receita atualizada
     * @throws ReceitasNotFoundException se não encontrar a receita com o ID especificado
     * @throws SecurityException se o usuário não tiver permissão para atualizar a receita, ou seja, se a receita não pertencer ao usuário
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public ReceitasModel update(Integer id, ReceitasModel receita, UsuarioModel usuario) {
        ReceitasModel _receita = findById(id, usuario);
        saldoService.update(_receita.getUsuario(), receita, _receita.getQuantia());
        _receita.setDescricao(receita.getDescricao());
        _receita.setQuantia(receita.getQuantia());
        _receita.setTaxa(receita.getTaxa());
        return receitasRepository.save(_receita);
    }

    /**
     * Remove uma receita do sistema pelo ID
     * @param id O ID da receita a ser removida
     * @param usuario O usuário que está solicitando a remoção
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.1
     */
    public void delete(Integer id, UsuarioModel usuario) {
        saldoService.update(usuario, BigDecimal.valueOf(saldoService.findLastSaldo(usuario).getQuantia()).subtract(BigDecimal.valueOf(findById(id, usuario).getQuantia())));
        receitasRepository.delete(findById(id, usuario));
    }

    /**
     * Busca receitas dentro de um intervalo de datas para um usuário específico
     * @param start Data inicial do intervalo
     * @param end Data final do intervalo
     * @param usuario Usuário associado às receitas
     * @return Lista de receitas dentro do intervalo especificado
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.1
     */
    public List<ReceitasModel> findByDataBetween(LocalDate start, LocalDate end, UsuarioModel usuario) {
        return receitasRepository.findByDataBetweenAndUsuario(start, end, usuario);
    }
}
