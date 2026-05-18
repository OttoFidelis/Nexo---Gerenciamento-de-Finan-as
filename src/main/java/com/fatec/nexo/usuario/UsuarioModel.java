package com.fatec.nexo.usuario;

import com.fatec.nexo.usuario.util.EmailUtil;
import com.fatec.nexo.usuario.util.NomeUtil;
import com.fatec.nexo.usuario.util.SenhaUtil;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import lombok.Data;

/**
 * Modelo que representa um usuário no sistema
 * @author Otto Fidelis
 * @since 1.0
 * @version 1.1
 */
@Table(name = "Usuario")
@Entity
@Data
public class UsuarioModel {
    /**
     * Email do usuário, usado como identificador único
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    @Id
    @NotBlank(message = "Email é obrigatório")
    @Email(message = "Email inválido")
    @Size(max = 255, message = "Email deve ter no máximo 255 caracteres")
    private String email;

    /**
     * Nome completo do usuário
     * Campo obrigatório
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    @Column(nullable = false)
    @NotBlank(message = "Nome é obrigatório")
    @Size(min = 2, max = 120, message = "Nome deve ter entre 2 e 120 caracteres")
    private String nome;

    /**
     * Senha criptografada do usuário
     * Campo obrigatório
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    @Column(nullable = false)
    @NotBlank(message = "Senha é obrigatória")
    @Size(min = 8, max = 100, message = "Senha deve ter entre 8 e 100 caracteres")
    private String senha;

    /**
     * Número de tentativas de login falhas consecutivas
     */
    @Column(nullable = false)
    private int failedLoginAttempts = 0;

    /**
     * Se definido, usuário permanece bloqueado até esse instante
     */
    @Column(nullable = true)
    private Instant lockedUntil;

    @Column(nullable = false)
    private boolean ativo = true;

    /**
     * Construtor padrão
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.0
     */
    public UsuarioModel() {
    }

    /**
     * Construtor com parâmetros que valida e criptografa os dados
     * @param email Email do usuário
     * @param nome Nome completo do usuário
     * @param senha Senha do usuário (será criptografada)
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.1
     */
    public UsuarioModel(String email, String nome) {
        this.email = EmailUtil.setEmail(email);
        this.nome = NomeUtil.setNome(nome);
    }

    /**
     * Define o nome do usuário com validação
     * @param nome Nome a ser definido
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.1
     */
    public void setNome(String nome) {
        this.nome = NomeUtil.setNome(nome);
    }
    
    /**
     * Define o email do usuário com validação
     * @param email Email a ser definido
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.1
     */
    public void setEmail(String email) {
        this.email = EmailUtil.setEmail(email);
    }

    /**
     * Retorna a senha armazenada no banco
     * @return Senha criptografada
     * @author Otto Fidelis
     * @since 1.0
     * @version 1.2
     */
    public String getSenha() {
        return this.senha;
    }

    /**
     * Retorna a senha encriptada armazenada no banco
     * Usado apenas pelo Spring Security para comparação
     * @return Senha encriptada (Base64)
     * @author Otto Fidelis
     * @since 2.0
     * @version 1.0
     */
    public String getSenhaEncriptada() {
        return this.senha;
    }

    /**
     * Define a senha já criptografada, sem aplicar novo hash.
     * @param senhaEncriptada Senha já criptografada
     * @author Otto Fidelis
     * @since 2.0
     * @version 1.0
     */
    public void setSenhaEncriptada(String senhaEncriptada) {
        this.senha = senhaEncriptada;
    }
}
