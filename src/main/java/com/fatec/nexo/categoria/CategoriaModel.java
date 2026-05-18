package com.fatec.nexo.categoria;

import com.fatec.nexo.saldo.SaldoModel;
import com.fatec.nexo.usuario.UsuarioModel;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Modelo que representa uma categoria no sistema
    * @author Otto Fidelis
    * @since 1.0
    * @version 1.1
 */
@Table(name = "Categoria")
@Entity
@Data
public class CategoriaModel {
    /**
     * Identificador único da categoria
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    /**
     * Nome da categoria
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    @NotBlank(message = "Nome da categoria é obrigatório")
    @Size(max = 80, message = "Nome da categoria deve ter no máximo 80 caracteres")
    private String nome;
    /**
     * Descrição breve da categoria
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    @Size(max = 255, message = "Descrição deve ter no máximo 255 caracteres")
    private String descricao;

    /**
     * Saldo associado à categoria
     * @author Otto Fidelis
     * @since 1.1
     * @version 1.0
     */
    @ManyToOne
    private SaldoModel saldo;

    public CategoriaModel() {
    }
}
