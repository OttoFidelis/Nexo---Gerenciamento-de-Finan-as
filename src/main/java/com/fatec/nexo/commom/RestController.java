package com.fatec.nexo.commom;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.fatec.nexo.usuario.UsuarioModel;
import com.fatec.nexo.usuario.UsuarioService;

@org.springframework.web.bind.annotation.RestController
@RequestMapping("/nexo")
public class RestController {
    private UsuarioService usuarioService;

    public RestController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    /*@GetMapping("/findAll")
    public Iterable<UsuarioModel> findAll(){
        return usuarioService.findAll();
    }*/

}
