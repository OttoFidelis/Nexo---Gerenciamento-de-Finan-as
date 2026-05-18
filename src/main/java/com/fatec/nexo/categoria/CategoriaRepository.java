package com.fatec.nexo.categoria;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.fatec.nexo.usuario.UsuarioModel;

/**
 * Repositório para operações CRUD na entidade Categoria
    * @author Otto Fidelis
    * @since 1.0
    * @version 1.0
 */
@Repository
public interface CategoriaRepository extends JpaRepository<CategoriaModel, Integer> {
      /**
      * Busca categorias associadas ao saldo de um usuário específico
      * @param usuario Usuário cujas categorias serão buscadas
      * @return Lista de categorias do usuário especificado
      * @author Otto Fidelis
      * @since 1.0
      * @version 1.0
      */
    List<CategoriaModel> findAllBySaldoUsuario(UsuarioModel usuario);
}
