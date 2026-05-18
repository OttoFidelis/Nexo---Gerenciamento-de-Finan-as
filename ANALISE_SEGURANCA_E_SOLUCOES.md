# Análise de Segurança - NEXO Backend

## ⚠️ PROBLEMAS CRÍTICOS IDENTIFICADOS

### 1. **EXPOSIÇÃO DE DADOS DO USUÁRIO EM FORMS OCULTOS**

#### Problema
- Dados do usuário (email) estão expostos em `<input type="hidden">` dentro de formulários HTML
- O HTML source code contém informações sensíveis visíveis a qualquer pessoa que inspecione o código

#### Exemplos Encontrados
```html
<!-- consultora.html (linha 737-755) -->
<form style="display: none;" method="POST" th:action="@{/nexo/despesas/adicionar}">
    <input type="hidden" name="email" th:value="${usuario.email}" />
    <input type="submit" id="btn-enviar-escondido"/>
</form>

<!-- adicionarDespsas.html -->
<form th:action="@{/nexo/despesas/buscar}" method="post">
    <input class="bg-light form-control border-0 small" type="text" name="q" 
           placeholder="Buscar despesas por descrição...">
    <input type="hidden" name="email" th:value="${usuario.email}" />
    <button class="btn btn-primary" type="submit"><i class="fas fa-search"></i></button>
</form>

<!-- redirectPost.html -->
<form th:action="${action}" method="post" id="redirectForm" th:object="${usuario}">
    <input type="hidden" name="email" th:value="${usuario.email}" />
</form>
```

#### Risco de Segurança
- **Exposição de Dados Pessoais**: Email visível no source code
- **CSRF (Cross-Site Request Forgery)**: Sem tokens CSRF, qualquer site pode fazer requisições
- **Falsificação de Identidade**: Qualquer pessoa pode enviar POST com outro email
- **Rastreamento**: Emails podem ser capturados por proxies ou man-in-the-middle

#### Nível de Severidade
🔴 **CRÍTICO** - Violação de segurança direta

---

### 2. **NAVEGAÇÃO VIA POST AO INVÉS DE GET**

#### Problema
- Todas as mudanças de página usam formulários POST ocultos
- Dados de navegação (que não alteram estado) são enviados via POST
- Uso de `redirectPost.html` para fazer submit automático

#### Endpoints Afetados
```
POST /nexo/consultora           - Deveria ser GET
POST /nexo/despesas/adicionar   - Deveria ser GET
POST /nexo/receitas/adicionar   - Deveria ser GET
POST /nexo/categoria/adicionar  - Deveria ser GET
POST /nexo/verificarCodigo      - Deveria usar GET com @RequestParam
POST /nexo/senha/alterar        - Deveria ser GET
```

#### Problemas
- Impossível usar bookmarks/compartilhar links
- Dificulta testes e automação
- Viola semântica REST (POST = alteração, GET = consulta)
- JavaScript desabilitado = navegação quebrada
- Histórico do browser não funciona corretamente

#### Nível de Severidade
🟡 **ALTO** - Problema de design e usabilidade com risco de segurança

---

### 3. **AUSÊNCIA DE CONTROLE DE SESSÃO HTTP**

#### Problema
- Não há uso de `HttpSession`, `@SessionAttributes` ou autenticação de sessão
- Cada requisição passa manualmente dados do usuário via form
- Sem Spring Security configured
- Sem tokens de sessão

#### Impacto
```java
// Exemplo do problema no ViewController.java
@PostMapping("/consultora")
public ModelAndView consultora(@ModelAttribute UsuarioModel usuario) {
    // 'usuario' vem diretamente do formulário POST
    // Qualquer pessoa pode enviar outro email!
    UsuarioModel _usuario = usuarioService.findById(usuario.getEmail(), usuario);
}
```

#### Vulnerabilidades
- **Privilege Escalation**: Aplicação confía em dados do cliente
- **Impersonation**: Usuário A pode se passar por usuário B
- **Ausência de Autenticação Real**: Sem validação de sessão no servidor
- **Sem Proteção CSRF**: Sem tokens anti-CSRF

#### Nível de Severidade
🔴 **CRÍTICO** - Falha fundamental de segurança

---

### 4. **VALIDAÇÃO FRACA DE AUTORIZAÇÃO**

#### Problema Atual
```java
public UsuarioModel findById(String email, UsuarioModel usuario) {
    // Verifica se o email do usuário passado é diferente do email solicitado
    if(usuario.getEmail() == null ? email != null : !usuario.getEmail().equals(email)) {
        throw new SecurityException("Acesso negado!");
    }
    return usuarioRepository.findById(email).orElseThrow(...);
}
```

#### Problemas
- Depende de dados do cliente (`usuario.getEmail()`)
- Sem validação de sessão autêntica
- Sem registro de auditoria
- Sem limites de taxa (rate limiting)
- Sem proteção contra brute force

#### Exemplos de Ataque
```bash
# Atacante pode enviar:
POST /nexo/despesas/adicionar
Content-Type: application/x-www-form-urlencoded

email=usuario_alvo@exemplo.com&email=invasor@exemplo.com

# Sem sessão legítima, não há como distinguir
```

#### Nível de Severidade
🔴 **CRÍTICO** - Bypass de autenticação

---

### 5. **AUSÊNCIA DE SPRING SECURITY**

#### Problema
- `pom.xml` não contém dependência de Spring Security
- Sem suporte automático a:
  - Proteção CSRF
  - Autenticação de sessão
  - Autorização de endpoints
  - Criptografia de senhas
  - Rate limiting

#### Nível de Severidade
🔴 **CRÍTICO** - Falta infraestrutura de segurança

---

## ✅ SOLUÇÕES RECOMENDADAS

### SOLUÇÃO 1: Implementar Controle de Sessão HTTP

#### 1a. Adicionar Spring Security ao `pom.xml`
```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-security</artifactId>
</dependency>
```

#### 1b. Criar classe de Configuração de Segurança
```java
@Configuration
@EnableWebSecurity
public class SecurityConfig {
    
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(authz -> authz
                .requestMatchers("/nexo/login", "/nexo/cadastrar", "/css/**", "/js/**")
                    .permitAll()
                .anyRequest()
                    .authenticated()
            )
            .formLogin(login -> login
                .loginPage("/nexo/login")
                .loginProcessingUrl("/nexo/login")
                .defaultSuccessUrl("/nexo/consultora", true)
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/nexo/logout")
                .deleteCookies("JSESSIONID")
            )
            .sessionManagement(session -> session
                .sessionFixationProtection(SessionFixationProtection.MITIGATE)
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            )
            .csrf(csrf -> csrf.enable()); // Proteção CSRF ativada
            
        return http.build();
    }
}
```

#### 1c. Remover dados de usuário do formulário
- Dados de sessão devem vir de `SecurityContextHolder.getContext().getAuthentication()`
- Não enviar email/usuário em formulários

### SOLUÇÃO 2: Refatorar Navegação de POST para GET

#### 2a. Consultas devem ser GET
```java
// ANTES (INSEGURO)
@PostMapping("/despesas/adicionar")
public ModelAndView adicionarDespesa(@ModelAttribute UsuarioModel usuario) { }

// DEPOIS (SEGURO)
@GetMapping("/despesas/adicionar")
public ModelAndView adicionarDespesa() {
    UserDetails user = 
        (UserDetails) SecurityContextHolder.getContext()
            .getAuthentication().getPrincipal();
    // Obter usuário da sessão autêntica, não do formulário
}
```

#### 2b. Remover redirectPost.html
- Substituir por redirecionamentos normais com `redirect:`
- Usar JavaScript moderno para navegação quando necessário

#### 2c. Usar links normais no HTML
```html
<!-- ANTES -->
<form style="display: none;" method="POST" th:action="@{/nexo/despesas/adicionar}">
    <input type="submit" id="btn-enviar-escondido"/>
</form>

<!-- DEPOIS -->
<a href="#" th:href="@{/nexo/despesas/adicionar}" class="nav-link">
    <i class="fas fa-table"></i><span>Despesas</span>
</a>
```

### SOLUÇÃO 3: Usar Spring Security UserDetails

#### 3a. Implementar UserDetailsService
```java
@Service
public class NexoUserDetailsService implements UserDetailsService {
    
    private final UsuarioRepository usuarioRepository;
    
    @Override
    public UserDetails loadUserByUsername(String email) 
            throws UsernameNotFoundException {
        UsuarioModel usuario = usuarioRepository.findById(email)
            .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
        
        return User.builder()
            .username(usuario.getEmail())
            .password(usuario.getSenha()) // já criptografada
            .roles("USER")
            .build();
    }
}
```

#### 3b. Obter usuário autenticado no Controller
```java
@GetMapping("/consultora")
public ModelAndView consultora(Principal principal) {
    // 'principal' vem de SessionContext autêntico
    String email = principal.getName();
    UsuarioModel usuario = usuarioService.findById(email);
    // ... resto do código
}

// OU usando annotation @AuthenticationPrincipal
@GetMapping("/consultora")
public ModelAndView consultora(@AuthenticationPrincipal UserDetails user) {
    String email = user.getUsername();
    UsuarioModel usuario = usuarioService.findById(email);
}
```

### SOLUÇÃO 4: Remover Dados Sensíveis dos Templates

#### 4a. Limpar formulários de dados de usuário
```html
<!-- REMOVER TODAS ESSAS OCORRÊNCIAS -->
<input type="hidden" name="email" th:value="${usuario.email}" />
<input type="hidden" name="usuarioEmail" th:value="${usuario.email}" />

<!-- A sessão HTTP carrega o usuário automaticamente -->
```

#### 4b. Templates devem conter apenas dados não-sensíveis
- Apenas dados de apresentação (nomes, valores formatados)
- Nunca: emails, IDs internos, tokens, senhas

### SOLUÇÃO 5: Implementar CSRF Token

#### 5a. Ativar proteção CSRF (já incluído no SecurityConfig acima)
```java
.csrf(csrf -> csrf.enable())
```

#### 5b. Incluir token em formulários
```html
<!-- Thymeleaf inclui automaticamente se csrf estiver ativado -->
<form method="post" th:action="@{/nexo/despesas/criar}">
    <!-- Thymeleaf adiciona automaticamente: -->
    <!-- <input type="hidden" name="_csrf" value="..."/> -->
    
    <!-- resto do formulário -->
</form>
```

---

## 🔄 IMPACTO DAS MUDANÇAS

### Frontend
- ✅ URLs normais e compartilháveis
- ✅ Bookmarks funcionam
- ✅ Navegação sem JavaScript funciona
- ✅ Histórico do browser funciona
- ✅ Sem dados sensíveis no HTML source

### Backend
- ✅ Código mais limpo (dados de sessão gerenciados)
- ✅ Validação de segurança automática
- ✅ Conformidade com OWASP Top 10
- ✅ Compatível com ferramentas de segurança

### Segurança
- ✅ Proteção contra CSRF
- ✅ Autenticação real baseada em sessão
- ✅ Autorização verificada no servidor
- ✅ Sem exposição de dados no cliente
- ✅ Proteção contra impersonation

---

## 📋 CHECKLIST DE IMPLEMENTAÇÃO

- [ ] Adicionar Spring Security ao pom.xml
- [ ] Criar `SecurityConfig.java`
- [ ] Implementar `NexoUserDetailsService`
- [ ] Refatorar endpoints POST → GET
- [ ] Remover `redirectPost.html`
- [ ] Remover inputs hidden com dados de usuário
- [ ] Usar `Principal` ou `@AuthenticationPrincipal` nos controllers
- [ ] Adicionar proteção CSRF ao SecurityConfig
- [ ] Testar autenticação
- [ ] Testar navegação sem formulários
- [ ] Verificar proteção contra CSRF
- [ ] Testar impersonation (deve falhar)

---

## 📚 REFERÊNCIAS

- [OWASP Top 10](https://owasp.org/www-project-top-ten/)
- [Spring Security Documentation](https://spring.io/projects/spring-security)
- [CSRF Protection](https://owasp.org/www-community/attacks/csrf)
- [Session Management](https://owasp.org/www-community/controls/Manage_Authentication#Session_Management)
- [Secure by Design](https://cheatsheetseries.owasp.org/)

