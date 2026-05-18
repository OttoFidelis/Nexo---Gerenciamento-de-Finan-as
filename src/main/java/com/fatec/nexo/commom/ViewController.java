package com.fatec.nexo.commom;

import java.security.Principal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import com.fatec.nexo.categoria.CategoriaModel;
import com.fatec.nexo.categoria.CategoriaService;
import com.fatec.nexo.despesas.DespesasModel;
import com.fatec.nexo.despesas.DespesasService;
import com.fatec.nexo.receitas.ReceitasModel;
import com.fatec.nexo.receitas.ReceitasService;
import com.fatec.nexo.saldo.SaldoModel;
import com.fatec.nexo.saldo.SaldoService;
import com.fatec.nexo.usuario.UsuarioModel;
import com.fatec.nexo.usuario.UsuarioService;
import com.fatec.nexo.usuario.exceptions.UsuarioNotFoundException;

@Controller
@RequestMapping("/nexo")
/**
 * Controlador responsável pela exibição das páginas de usuários pelo thymeleaf
 * 
 * @author Otto Fidelis
 * @since 1.0
 * @version 1.0
 */
public class ViewController {
    private final PasswordEncoder passwordEncoder;
    private static final String RECOVERY_EMAIL_ATTR = "recoveryEmail";
    private static final String RECOVERY_CODE_ATTR = "recoveryCode";
    private static final String RECOVERY_CODE_TIMESTAMP_ATTR = "recoveryCodeTimestamp";
    private static final String RECOVERY_CODE_ATTEMPTS_ATTR = "recoveryCodeAttempts";
    private static final String RECOVERY_VERIFIED_ATTR = "recoveryVerified";
    private static final long RECOVERY_CODE_TIMEOUT_MS = 15 * 60 * 1000; // 15 minutes
    private static final int MAX_RECOVERY_ATTEMPTS = 5;

    private UsuarioService usuarioService;
    private SaldoService saldoService;
    private DespesasService despesasService;
    private ReceitasService receitasService;
    private CategoriaService categoriaService;

    public ViewController(UsuarioService usuarioService, SaldoService saldoService,
            DespesasService despesasService, ReceitasService receitasService, CategoriaService categoriaService, PasswordEncoder passwordEncoder) {
        this.usuarioService = usuarioService;
        this.saldoService = saldoService;
        this.despesasService = despesasService;
        this.receitasService = receitasService;
        this.categoriaService = categoriaService;
        this.passwordEncoder = passwordEncoder;
    }

    @ModelAttribute("despesa")
    public DespesasModel defaultDespesa() {
        return new DespesasModel();
    }

    @ModelAttribute("receita")
    public com.fatec.nexo.receitas.ReceitasModel defaultReceita() {
        return new com.fatec.nexo.receitas.ReceitasModel();
    }

    @GetMapping("/login")
    public String login() {
        return "index";
    }

    @GetMapping("/consultora")
    public ModelAndView consultora(Principal principal) {
        ModelAndView mv = new ModelAndView("consultora");
        try {
            // Obter email do usuário autenticado pela sessão
            String email = principal.getName();

            UsuarioModel usuario = usuarioService.findById(email);
            SaldoModel saldo = saldoService.findLastSaldo(usuario);
            if (saldo == null)
                saldo = new SaldoModel();

            List<DespesasModel> despesas = despesasService.findByUsuario(usuario);
            if (despesas == null)
                despesas = java.util.Collections.emptyList();

            List<ReceitasModel> receitas = receitasService.findByUsuario(usuario);
            if (receitas == null)
                receitas = java.util.Collections.emptyList();

            mv.addObject("usuario", usuario);
            mv.addObject("saldo", saldo);
            mv.addObject("despesas", despesas);
            mv.addObject("ultimaDespesaData", findUltimaDespesa(despesas));
            mv.addObject("receitas", receitas);
            adicionarDadosGrafico(mv, despesas, receitas);

            return mv;
        } catch (Exception e) {
            mv.addObject("error", e.getMessage());
        }
        return mv;
    }

    /**
     * Método auxiliar para processar dados de receitas e despesas por mês
     */
    private void adicionarDadosGrafico(ModelAndView mv, List<DespesasModel> despesas, List<ReceitasModel> receitas) {
        // Mapa para armazenar valores por mês (1-12)
        Map<Integer, Double> receitasPorMes = new LinkedHashMap<>();
        Map<Integer, Double> despesasPorMes = new LinkedHashMap<>();
        // Mapas para armazenar soma por categoria
        Map<String, Double> despesasPorCategoria = new LinkedHashMap<>();
        Map<String, Double> receitasPorCategoria = new LinkedHashMap<>();

        // Inicializar todos os meses com zero
        for (int i = 1; i <= 12; i++) {
            receitasPorMes.put(i, 0.0);
            despesasPorMes.put(i, 0.0);
        }

        // Agrupar receitas por mês
        for (ReceitasModel receita : receitas) {
            if (receita.getData() != null) {
                int mes = receita.getData().getMonthValue();
                double valorAtual = receitasPorMes.get(mes);
                receitasPorMes.put(mes, valorAtual + receita.getQuantia());
            }
            // Somar por categoria (receitas)
            String cat = (receita.getCategoria() != null && receita.getCategoria().getNome() != null)
                    ? receita.getCategoria().getNome()
                    : "Sem categoria";
            receitasPorCategoria.put(cat, receitasPorCategoria.getOrDefault(cat, 0.0) + receita.getQuantia());
        }

        // Agrupar despesas por mês
        for (DespesasModel despesa : despesas) {
            if (despesa.getData() != null) {
                int mes = despesa.getData().getMonthValue();
                double valorAtual = despesasPorMes.get(mes);
                despesasPorMes.put(mes, valorAtual + despesa.getQuantia());
            }
            // Somar por categoria (despesas)
            String cat = (despesa.getCategoria() != null && despesa.getCategoria().getNome() != null)
                    ? despesa.getCategoria().getNome()
                    : "Sem categoria";
            despesasPorCategoria.put(cat, despesasPorCategoria.getOrDefault(cat, 0.0) + despesa.getQuantia());
        }

        // Converter para listas para usar no Thymeleaf
        List<String> valoresReceitas = new ArrayList<>();
        List<String> valoresDespesas = new ArrayList<>();

        for (int i = 1; i <= 12; i++) {
            valoresReceitas.add(String.format("%.2f", receitasPorMes.get(i)).replace(".", ","));
            valoresDespesas.add(String.format("%.2f", despesasPorMes.get(i)).replace(".", ","));
        }

        mv.addObject("receitasPorMes", valoresReceitas);
        mv.addObject("despesasPorMes", valoresDespesas);

        // ===== DADOS SEMANAIS =====
        // Últimos 28 dias com um ponto por dia, labels nos domingos
        LocalDate hoje = LocalDate.now();
        List<String> semanasLabels = new ArrayList<>();
        List<String> semanasReceitas = new ArrayList<>();
        List<String> semanasDespesas = new ArrayList<>();

        for (int i = 27; i >= 0; i--) {
            LocalDate dia = hoje.minusDays(i);
            String label = "";
            if (dia.getDayOfWeek().getValue() == 7) {
                LocalDate fim = dia.plusDays(6);
                label = dia.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")) + " - " +
                        fim.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"));
            }
            semanasLabels.add(label);

            double recDia = 0.0;
            double desDia = 0.0;
            for (ReceitasModel r : receitas) {
                if (r.getData() != null && r.getData().isEqual(dia)) {
                    recDia += r.getQuantia();
                }
            }
            for (DespesasModel d : despesas) {
                if (d.getData() != null && d.getData().isEqual(dia)) {
                    desDia += d.getQuantia();
                }
            }
            semanasReceitas.add(String.format("%.2f", recDia).replace(".", ","));
            semanasDespesas.add(String.format("%.2f", desDia).replace(".", ","));
        }

        mv.addObject("semanasLabels", semanasLabels);
        mv.addObject("semanasReceitas", semanasReceitas);
        mv.addObject("semanasDespesas", semanasDespesas);

        // ===== DADOS MENSAIS =====
        // Últimos 12 meses com um ponto por dia
        List<String> mesesLabels = new ArrayList<>();
        List<String> mesesReceitas = new ArrayList<>();
        List<String> mesesDespesas = new ArrayList<>();

        // Começar do primeiro dia do mês de 11 meses atrás
        LocalDate inicioMes = hoje.minusMonths(11).withDayOfMonth(1);
        LocalDate fimPeriodo = hoje;

        LocalDate mesAnterior = null;
        for (LocalDate dia = inicioMes; !dia.isAfter(fimPeriodo); dia = dia.plusDays(1)) {
            // Label apenas no primeiro dia de cada mês
            String label = "";
            if (mesAnterior == null || dia.getMonthValue() != mesAnterior.getMonthValue()) {
                label = dia.format(
                        java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.forLanguageTag("pt-BR")));
                mesAnterior = dia;
            }
            mesesLabels.add(label);

            double recDia = 0.0;
            double desDia = 0.0;
            for (ReceitasModel r : receitas) {
                if (r.getData() != null && r.getData().isEqual(dia)) {
                    recDia += r.getQuantia();
                }
            }
            for (DespesasModel d : despesas) {
                if (d.getData() != null && d.getData().isEqual(dia)) {
                    desDia += d.getQuantia();
                }
            }
            mesesReceitas.add(String.format("%.2f", recDia).replace(".", ","));
            mesesDespesas.add(String.format("%.2f", desDia).replace(".", ","));
        }

        mv.addObject("mesesLabels", mesesLabels);
        mv.addObject("mesesReceitas", mesesReceitas);
        mv.addObject("mesesDespesas", mesesDespesas);

        // ===== DADOS ANUAIS =====
        // Últimos 5 anos com um ponto por mês (60 pontos), labels apenas nos anos
        List<String> anosLabels = new ArrayList<>();
        List<String> anosReceitas = new ArrayList<>();
        List<String> anosDespesas = new ArrayList<>();

        int anoAtual = hoje.getYear();
        for (int i = 4; i >= 0; i--) {
            int ano = anoAtual - i;

            for (int mes = 1; mes <= 12; mes++) {
                // Label apenas no primeiro mês de cada ano
                String label = "";
                if (mes == 1) {
                    label = String.valueOf(ano);
                }
                anosLabels.add(label);

                double recMes = 0.0;
                double desMes = 0.0;
                for (ReceitasModel r : receitas) {
                    if (r.getData() != null && r.getData().getYear() == ano && r.getData().getMonthValue() == mes) {
                        recMes += r.getQuantia();
                    }
                }
                for (DespesasModel d : despesas) {
                    if (d.getData() != null && d.getData().getYear() == ano && d.getData().getMonthValue() == mes) {
                        desMes += d.getQuantia();
                    }
                }
                anosReceitas.add(String.format("%.2f", recMes).replace(".", ","));
                anosDespesas.add(String.format("%.2f", desMes).replace(".", ","));
            }
        }

        mv.addObject("anosLabels", anosLabels);
        mv.addObject("anosReceitas", anosReceitas);
        mv.addObject("anosDespesas", anosDespesas);

        // Converter mapas de categorias para listas (ordem de inserção preservada)
        List<String> despesasCatLabels = new ArrayList<>(despesasPorCategoria.keySet());
        List<Double> despesasCatValores = new ArrayList<>(despesasPorCategoria.values());
        List<String> receitasCatLabels = new ArrayList<>(receitasPorCategoria.keySet());
        List<Double> receitasCatValores = new ArrayList<>(receitasPorCategoria.values());

        mv.addObject("despesasCategoriasLabels", despesasCatLabels);
        mv.addObject("despesasCategoriasValores", despesasCatValores);
        mv.addObject("receitasCategoriasLabels", receitasCatLabels);
        mv.addObject("receitasCategoriasValores", receitasCatValores);

        // Saldo por categoria (receitas - despesas)
        Map<String, Double> saldoPorCategoria = new LinkedHashMap<>();
        // Unir todas as categorias de ambos os mapas
        for (String c : receitasPorCategoria.keySet()) {
            saldoPorCategoria.put(c, 0.0);
        }
        for (String c : despesasPorCategoria.keySet()) {
            saldoPorCategoria.putIfAbsent(c, 0.0);
        }
        // Calcular saldo
        for (Map.Entry<String, Double> e : saldoPorCategoria.entrySet()) {
            double rec = receitasPorCategoria.getOrDefault(e.getKey(), 0.0);
            double des = despesasPorCategoria.getOrDefault(e.getKey(), 0.0);
            saldoPorCategoria.put(e.getKey(), rec - des);
        }
        // Converter para listas e calcular máximo absoluto p/ normalização
        List<String> saldoCatLabels = new ArrayList<>(saldoPorCategoria.keySet());
        List<Double> saldoCatValores = new ArrayList<>(saldoPorCategoria.values());
        double maxAbs = 0.0;
        for (Double v : saldoCatValores) {
            double abs = Math.abs(v);
            if (abs > maxAbs)
                maxAbs = abs;
        }
        if (maxAbs == 0.0)
            maxAbs = 1.0; // evita divisão por zero

        mv.addObject("saldoCategoriasLabels", saldoCatLabels);
        mv.addObject("saldoCategoriasValores", saldoCatValores);
        mv.addObject("saldoCategoriasMaxAbs", maxAbs);
    }

    @GetMapping("/cadastrar")
    public ModelAndView cadastro() {
        ModelAndView mv = new ModelAndView("register");
        mv.addObject("usuario", new UsuarioModel());
        return mv;
    }

    @PostMapping("/cadastro")
    public ModelAndView cadastro(@Valid @ModelAttribute UsuarioModel usuario, BindingResult bindingResult) {
        ModelAndView mv = new ModelAndView("consultora");
        try {
            if (bindingResult.hasErrors()) {
                ModelAndView mvErro = new ModelAndView("register");
                mvErro.addObject("usuario", usuario);
                mvErro.addObject("error", firstValidationError(bindingResult, "Dados de cadastro inválidos."));
                return mvErro;
            }
            UsuarioModel _usuario = usuarioService.create(usuario);
            SaldoModel saldo = saldoService.create(_usuario);
            List<DespesasModel> despesas = despesasService.findByUsuario(_usuario);
            if (despesas == null)
                despesas = new ArrayList<>();
            List<ReceitasModel> receitas = receitasService.findByUsuario(_usuario);
            if (receitas == null)
                receitas = new ArrayList<>();
            mv.addObject("usuario", _usuario);
            mv.addObject("saldo", saldo);
            mv.addObject("despesas", despesas);
            mv.addObject("receitas", receitas);

            // Adicionar dados do gráfico
            adicionarDadosGrafico(mv, despesas, receitas);
            return mv;
        } catch (Exception e) {
            ModelAndView mvErro = new ModelAndView("registerErro");
            return mvErro;
        }
    }


    @GetMapping("/enviarEmail")
    public String enviarEmail() {
        return "enviarEmail";
    }

@PostMapping("/verificarCodigo")
public ModelAndView enviarEmail(
        @RequestParam("email") String email,
        HttpSession session) {

    System.out.println("POST /verificarCodigo EXECUTADO");
    System.out.println("EMAIL: " + email);

    ModelAndView mv = new ModelAndView("enviarCodigo");

    try {
        UsuarioModel usuario = usuarioService.findById(email);
        String codigo = usuarioService.enviarMail(email);
        System.out.println("CODIGO GERADO: " + codigo);

        session.setAttribute(RECOVERY_EMAIL_ATTR, usuario.getEmail());
        session.setAttribute(RECOVERY_CODE_TIMESTAMP_ATTR, System.currentTimeMillis());
        session.setAttribute(RECOVERY_CODE_ATTEMPTS_ATTR, 0);

        mv.addObject("message", "Email enviado com sucesso!");
        return mv;

    } catch (Exception e) {
        e.printStackTrace();
        mv.addObject("error", e.getMessage());
        return mv;
    }
}

    @GetMapping("/categoria/adicionar")
    public ModelAndView adicionarCategoria(Principal principal) {
        ModelAndView mv = new ModelAndView("adicionarCategoria");
        try {
            UsuarioModel _usuario = usuarioService.findById(principal.getName());
            mv.addObject("usuario", _usuario);
            mv.addObject("saldo", saldoService.findLastSaldo(_usuario));
            mv.addObject("categoria", new CategoriaModel());
        } catch (Exception e) {
            mv.addObject("error", e.getMessage());
        }
        return mv;
    }

    @PostMapping("/senha/alterar")
    public ModelAndView alterarSenha(@RequestParam("codigo") String codigo, HttpSession session) {
        try {
            String recoveryEmail = (String) session.getAttribute(RECOVERY_EMAIL_ATTR);
            Long recoveryCodeTimestamp = (Long) session.getAttribute(RECOVERY_CODE_TIMESTAMP_ATTR);
            Integer recoveryAttempts = (Integer) session.getAttribute(RECOVERY_CODE_ATTEMPTS_ATTR);

            if (recoveryEmail == null || recoveryCodeTimestamp == null) {
                return new ModelAndView("enviarEmailErro");
            }

            if (recoveryAttempts == null) {
                recoveryAttempts = 0;
            }

            // Check if code has expired
            long elapsedTime = System.currentTimeMillis() - recoveryCodeTimestamp;
            if (elapsedTime > RECOVERY_CODE_TIMEOUT_MS) {
                session.removeAttribute(RECOVERY_EMAIL_ATTR);
                session.removeAttribute(RECOVERY_CODE_TIMESTAMP_ATTR);
                session.removeAttribute(RECOVERY_CODE_ATTEMPTS_ATTR);
                ModelAndView mv = new ModelAndView("enviarEmail");
                mv.addObject("error", "O código de recuperação expirou. Por favor, solicite um novo código.");
                return mv;
            }

            // Check if max attempts exceeded
            if (recoveryAttempts >= MAX_RECOVERY_ATTEMPTS) {
                session.removeAttribute(RECOVERY_EMAIL_ATTR);
                session.removeAttribute(RECOVERY_CODE_TIMESTAMP_ATTR);
                session.removeAttribute(RECOVERY_CODE_ATTEMPTS_ATTR);
                ModelAndView mv = new ModelAndView("enviarEmail");
                mv.addObject("error", "Máximo de tentativas excedido. Por favor, solicite um novo código.");
                return mv;
            }

            // verify token against repository via service
            boolean valid = usuarioService.verifyPasswordResetToken(recoveryEmail, codigo != null ? codigo.trim() : "");
            if (!valid) {
                recoveryAttempts++;
                session.setAttribute(RECOVERY_CODE_ATTEMPTS_ATTR, recoveryAttempts);
                int attemptsRemaining = MAX_RECOVERY_ATTEMPTS - recoveryAttempts;
                ModelAndView mv = new ModelAndView("enviarCodigo");
                mv.addObject("error", "Código inválido! Tentativas restantes: " + attemptsRemaining + ".");
                return mv;
            }

            session.setAttribute(RECOVERY_VERIFIED_ATTR, Boolean.TRUE);
            return new ModelAndView("mudarSenha");
        } catch (Exception e) {
            ModelAndView mv = new ModelAndView("enviarEmailErro");
            mv.addObject("error", e.getMessage());
            return mv;
        }
    }

    @PostMapping("/alterarSenha")
    public ModelAndView alterarSenha(@RequestParam("senha") String senha,
            @RequestParam("confirmarSenha") String confirmarSenha,
            HttpSession session) {
        try {
            String recoveryEmail = (String) session.getAttribute(RECOVERY_EMAIL_ATTR);
            Boolean recoveryVerified = (Boolean) session.getAttribute(RECOVERY_VERIFIED_ATTR);

            if (recoveryEmail == null || recoveryVerified == null || !recoveryVerified.booleanValue()) {
                return new ModelAndView("enviarEmailErro");
            }

            if (senha == null || !senha.equals(confirmarSenha)) {
                ModelAndView mv = new ModelAndView("mudarSenha");
                mv.addObject("error", "As senhas não coincidem.");
                return mv;
            }

            UsuarioModel usuario = usuarioService.findById(recoveryEmail);
            usuario.setSenha(senha); // <-- Corrigido: seta a nova senha!
            usuarioService.updateSenha(usuario);

            session.removeAttribute(RECOVERY_EMAIL_ATTR);
            session.removeAttribute(RECOVERY_CODE_TIMESTAMP_ATTR);
            session.removeAttribute(RECOVERY_CODE_ATTEMPTS_ATTR);
            session.removeAttribute(RECOVERY_VERIFIED_ATTR);



            return new ModelAndView("redirect:/nexo/login");
        } catch (Exception e) {
            ModelAndView mv = new ModelAndView("mudarSenha");
            mv.addObject("error", e.getMessage());
            return mv;
        }
    }

    @GetMapping("/despesas/adicionar")
    public ModelAndView adicionarDespesa(Principal principal) {
        ModelAndView mv = new ModelAndView("adicionarDespsas");
        try {
            String email = principal.getName();
            UsuarioModel usuario = usuarioService.findById(email);

            mv.addObject("usuario", usuario);
            mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
            mv.addObject("categoria", new CategoriaModel());
            mv.addObject("despesa", new DespesasModel());
            mv.addObject("despesas", despesasService.findByUsuario(usuario));
            mv.addObject("saldo", saldoService.findLastSaldo(usuario));
        } catch (Exception e) {
            mv.addObject("error", e.getMessage());
        }
        return mv;
    }

    @GetMapping("/despesas/buscar")
    public ModelAndView buscarDespesas(
            @RequestParam("q") String q,
            Principal principal) {
        ModelAndView mv = new ModelAndView("adicionarDespsas");
        try {
            String email = principal.getName();
            UsuarioModel usuario = usuarioService.findById(email);

            mv.addObject("usuario", usuario);
            mv.addObject("saldo", saldoService.findLastSaldo(usuario));
            mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
            mv.addObject("categoria", new CategoriaModel());

            List<DespesasModel> despesas = despesasService.findByDescricaoForUsuario(q, usuario);
            mv.addObject("despesas", despesas);
            mv.addObject("despesa", new DespesasModel());
            mv.addObject("receitas", receitasService.findByUsuario(usuario));
            adicionarDadosGrafico(mv, despesas, receitasService.findByUsuario(usuario));
        } catch (Exception e) {
            mv.addObject("error", e.getMessage());
        }
        return mv;
    }

    @GetMapping("/receitas/adicionar")
    public ModelAndView adicionarReceita(Principal principal) {
        ModelAndView mv = new ModelAndView("adicionarReceitas");
        try {
            String email = principal.getName();
            UsuarioModel usuario = usuarioService.findById(email);
            mv.addObject("usuario", usuario);
            mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
            mv.addObject("categoria", new CategoriaModel());
            mv.addObject("receita", new ReceitasModel());
            mv.addObject("receitas", receitasService.findByUsuario(usuario));
            mv.addObject("saldo", saldoService.findLastSaldo(usuario));
        } catch (Exception e) {
            mv.addObject("error", e.getMessage());
        }
        return mv;
    }

    @GetMapping("/receitas/buscar")
    public ModelAndView buscarReceitas(
            @RequestParam("q") String q,
            Principal principal) {
        ModelAndView mv = new ModelAndView("adicionarReceitas");
        try {
            String email = principal.getName();
            UsuarioModel usuario = usuarioService.findById(email);
            mv.addObject("usuario", usuario);
            mv.addObject("saldo", saldoService.findLastSaldo(usuario));
            mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
            mv.addObject("categoria", new CategoriaModel());
            // search receitas
            List<ReceitasModel> receitas = receitasService.findByDescricaoForUsuario(q, usuario);
            mv.addObject("receitas", receitas);
            mv.addObject("receita", new ReceitasModel());
            mv.addObject("despesas", despesasService.findByUsuario(usuario));
            adicionarDadosGrafico(mv, despesasService.findByUsuario(usuario), receitas);
        } catch (Exception e) {
            mv.addObject("error", e.getMessage());
        }
        return mv;
    }

    @PostMapping("/categoria/criar")
    public ModelAndView criarCategoria(@Valid @ModelAttribute CategoriaModel categoria,
            BindingResult bindingResult,
            @RequestParam("saldoId") Integer saldoId,
            @RequestParam(value = "returnPage", required = false) String returnPage,
            Principal principal) {
        try {
            if (bindingResult.hasErrors()) {
                UsuarioModel usuario = usuarioService.findById(principal.getName());
                if ("receitas".equalsIgnoreCase(returnPage)) {
                    ModelAndView mv = new ModelAndView("adicionarReceitas");
                    List<ReceitasModel> receitas = receitasService.findByUsuario(usuario);
                    List<DespesasModel> despesas = despesasService.findByUsuario(usuario);
                    mv.addObject("usuario", usuario);
                    mv.addObject("saldo", saldoService.findLastSaldo(usuario));
                    mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
                    mv.addObject("categoria", categoria);
                    mv.addObject("receita", new ReceitasModel());
                    mv.addObject("receitas", receitas);
                    mv.addObject("despesas", despesas);
                    adicionarDadosGrafico(mv, despesas, receitas);
                    mv.addObject("error", firstValidationError(bindingResult, "Dados da categoria inválidos."));
                    return mv;
                }
                ModelAndView mv = new ModelAndView("adicionarDespsas");
                List<DespesasModel> despesas = despesasService.findByUsuario(usuario);
                List<ReceitasModel> receitas = receitasService.findByUsuario(usuario);
                mv.addObject("usuario", usuario);
                mv.addObject("saldo", saldoService.findLastSaldo(usuario));
                mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
                mv.addObject("categoria", categoria);
                mv.addObject("despesa", new DespesasModel());
                mv.addObject("despesas", despesas);
                mv.addObject("receitas", receitas);
                adicionarDadosGrafico(mv, despesas, receitas);
                mv.addObject("error", firstValidationError(bindingResult, "Dados da categoria inválidos."));
                return mv;
            }
            UsuarioModel usuario = usuarioService.findById(principal.getName());
            UsuarioModel _usuario = usuario;
            SaldoModel saldo = saldoService.findById(saldoId, _usuario);
            categoria.setSaldo(saldo);
            categoriaService.create(categoria, _usuario);
            if ("receitas".equalsIgnoreCase(returnPage)) {
                return new ModelAndView("redirect:/nexo/receitas/adicionar");
            } else {
                return new ModelAndView("redirect:/nexo/despesas/adicionar");
            }
        } catch (Exception e) {
            return new ModelAndView("redirect:/nexo/consultora?error=" + e.getMessage());
        }
    }

    /**
     * Retorna a data da última despesa (mais recente) da lista ou null se não
     * houver.
     */
    private java.time.LocalDate findUltimaDespesa(List<DespesasModel> despesas) {
        if (despesas == null || despesas.isEmpty())
            return null;
        java.time.LocalDate ultima = null;
        for (DespesasModel d : despesas) {
            if (d.getData() != null) {
                if (ultima == null || d.getData().isAfter(ultima)) {
                    ultima = d.getData();
                }
            }
        }
        return ultima;
    }

    @PostMapping("/despesas/criar")
    public ModelAndView criarDespesas(@Valid @ModelAttribute DespesasModel despesa,
        BindingResult bindingResult,
        @RequestParam("categoriaId") Integer categoriaId,
        Principal principal) {
        try {
            if (bindingResult.hasErrors()) {
                UsuarioModel usuario = usuarioService.findById(principal.getName());
                ModelAndView mv = new ModelAndView("adicionarDespsas");
                List<DespesasModel> despesas = despesasService.findByUsuario(usuario);
                List<ReceitasModel> receitas = receitasService.findByUsuario(usuario);
                mv.addObject("usuario", usuario);
                mv.addObject("saldo", saldoService.findLastSaldo(usuario));
                mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
                mv.addObject("categoria", new CategoriaModel());
                mv.addObject("despesa", despesa);
                mv.addObject("despesas", despesas);
                mv.addObject("receitas", receitas);
                adicionarDadosGrafico(mv, despesas, receitas);
                mv.addObject("error", firstValidationError(bindingResult, "Dados da despesa inválidos."));
                return mv;
            }
            UsuarioModel _usuario = usuarioService.findById(principal.getName());
            CategoriaModel categoria = categoriaService.findById(categoriaId, _usuario);
            despesa.setCategoria(categoria);
            despesa.setUsuario(_usuario);
            despesasService.create(despesa, _usuario);
            return new ModelAndView("redirect:/nexo/despesas/adicionar");
        } catch (Exception e) {
            return new ModelAndView("redirect:/nexo/despesas/adicionar?error=" + e.getMessage());
        }
    }

    @PostMapping("/receitas/criar")
    public ModelAndView criarReceitas(@Valid @ModelAttribute ReceitasModel receita,
            BindingResult bindingResult,
            @RequestParam("categoriaId") Integer categoriaId,
            Principal principal) {
        try {
            if (bindingResult.hasErrors()) {
                UsuarioModel usuario = usuarioService.findById(principal.getName());
                ModelAndView mv = new ModelAndView("adicionarReceitas");
                List<ReceitasModel> receitas = receitasService.findByUsuario(usuario);
                List<DespesasModel> despesas = despesasService.findByUsuario(usuario);
                mv.addObject("usuario", usuario);
                mv.addObject("saldo", saldoService.findLastSaldo(usuario));
                mv.addObject("categorias", categoriaService.findAllByUsuario(usuario));
                mv.addObject("categoria", new CategoriaModel());
                mv.addObject("receita", receita);
                mv.addObject("receitas", receitas);
                mv.addObject("despesas", despesas);
                adicionarDadosGrafico(mv, despesas, receitas);
                mv.addObject("error", firstValidationError(bindingResult, "Dados da receita inválidos."));
                return mv;
            }
            UsuarioModel _usuario = usuarioService.findById(principal.getName());
            CategoriaModel categoria = categoriaService.findById(categoriaId, _usuario);
            receita.setCategoria(categoria);
            receita.setUsuario(_usuario);
            receitasService.create(receita, _usuario);
            return new ModelAndView("redirect:/nexo/receitas/adicionar");
        } catch (Exception e) {
            return new ModelAndView("redirect:/nexo/receitas/adicionar?error=" + e.getMessage());
        }
    }

    private String firstValidationError(BindingResult bindingResult, String fallbackMessage) {
        if (bindingResult == null || !bindingResult.hasErrors()) {
            return fallbackMessage;
        }
        FieldError firstFieldError = bindingResult.getFieldErrors().stream().findFirst().orElse(null);
        if (firstFieldError != null && firstFieldError.getDefaultMessage() != null) {
            return firstFieldError.getDefaultMessage();
        }
        if (bindingResult.getGlobalError() != null && bindingResult.getGlobalError().getDefaultMessage() != null) {
            return bindingResult.getGlobalError().getDefaultMessage();
        }
        return fallbackMessage;
    }

    @PostMapping("/despesas/deletar/{id}")
    public String deletarDespesas(@PathVariable Integer id, Principal principal) {
        try {
            UsuarioModel usuario = usuarioService.findById(principal.getName());
            despesasService.delete(id, usuario);
            saldoService.update(usuario,
                    saldoService.findLastSaldo(usuario).calcularQuantiaReceitas(receitasService.findByUsuario(usuario))
                            .subtract(saldoService.findLastSaldo(usuario)
                                    .calcularQuantiaDespesas(despesasService.findByUsuario(usuario))));
            return "redirect:/nexo/despesas/adicionar";
        } catch (Exception e) {
            return "redirect:/nexo/despesas/adicionar?error=" + e.getMessage();
        }
    }

    @PostMapping("/receitas/deletar/{id}")
    public String deletarReceitas(@PathVariable Integer id, Principal principal) {
        try {
            UsuarioModel usuario = usuarioService.findById(principal.getName());
            receitasService.delete(id, usuario);
            saldoService.update(usuario,
                    saldoService.findLastSaldo(usuario).calcularQuantiaReceitas(receitasService.findByUsuario(usuario))
                            .subtract(saldoService.findLastSaldo(usuario)
                                    .calcularQuantiaDespesas(despesasService.findByUsuario(usuario))));
            return "redirect:/nexo/receitas/adicionar";
        } catch (Exception e) {
            return "redirect:/nexo/receitas/adicionar?error=" + e.getMessage();
        }
    }

    @PostMapping("/categoria/deletar/{id}")
    public String deletarCategoria(@PathVariable Integer id, Principal principal,
            @RequestParam(value = "returnPage", required = false) String returnPage) {
        try {
            UsuarioModel usuario = usuarioService.findById(principal.getName());
            List<ReceitasModel> receitas = receitasService.findByUsuario(usuario);
            List<DespesasModel> despesas = despesasService.findByUsuario(usuario);
            for (ReceitasModel r : receitas) {
                if (r.getCategoria() != null && r.getCategoria().getId().equals(id)) {
                    receitasService.delete(r.getId(), usuario);
                }
            }
            for (DespesasModel d : despesas) {
                if (d.getCategoria() != null && d.getCategoria().getId().equals(id)) {
                    despesasService.delete(d.getId(), usuario);
                }
            }
            saldoService.update(usuario,
                    saldoService.findLastSaldo(usuario).calcularQuantiaReceitas(receitasService.findByUsuario(usuario))
                            .subtract(saldoService.findLastSaldo(usuario)
                                    .calcularQuantiaDespesas(despesasService.findByUsuario(usuario))));
            categoriaService.deleteCategoria(id, usuario);
        } catch (Exception e) {
            return "redirect:" + ("receitas".equalsIgnoreCase(returnPage) ? "/nexo/receitas/adicionar" : "/nexo/despesas/adicionar")
                    + "?error=" + e.getMessage();
        }
        if ("receitas".equalsIgnoreCase(returnPage)) {
            return "redirect:/nexo/receitas/adicionar";
        } else {
            return "redirect:/nexo/despesas/adicionar";
        }
    }
}
