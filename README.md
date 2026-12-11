# HAZUNI SECRET

Projeto pessoal com uma prévia web e um launcher Android nativo para organizar aplicativos instalados. O launcher não clona nem altera os aplicativos escolhidos e não acessa credenciais bancárias.

## Android nativo

O módulo `android/` contém o aplicativo nativo:

- Cria um PIN de seis dígitos e protege o verificador com Android Keystore.
- Aplica bloqueio temporário após tentativas incorretas.
- Permite habilitar biometria do Android como alternativa ao PIN.
- Mostra os aplicativos em uma grade de ícones no launcher, com atalhos visuais para início, área privada, gerenciamento e segurança, além de um botão para voltar ao app anterior.
- Permite ocultar individualmente ou selecionar de uma vez todos os aplicativos pessoais compatíveis.
- Não solicita internet, acessibilidade, contatos, mensagens ou acesso a arquivos.

### Limite importante sobre ocultação

Para retirar os ícones selecionados da tela inicial do dia a dia, é necessário escolher **Hazuni Secret como app de início (launcher) padrão**. Na seleção, você pode marcar apps individualmente ou selecionar de uma vez todos os aplicativos pessoais compatíveis. Apps essenciais do sistema permanecem visíveis. A ocultação vale apenas dentro do Hazuni: os ícones podem aparecer nas Configurações do Android, em outro launcher ou em outras áreas do aparelho. O Hazuni não desinstala nem bloqueia os apps bancários; cada banco continua responsável pela própria senha.

### Gerar APK de teste no Windows

Requisitos: JDK 17 e Android SDK com a plataforma 36.

```powershell
cd android
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat assembleDebug
```

O APK de depuração será gerado em:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

### Primeiro uso no Galaxy A15

1. Transfira `app-debug.apk` para o telefone e instale-o. O Android pode pedir que você permita a instalação para o aplicativo usado para abrir o arquivo.
2. Abra Hazuni Secret, crie e confirme seu PIN de seis dígitos e escolha quais aplicativos pessoais deseja ocultar. Use **Selecionar todos os apps pessoais** para marcar todos os compatíveis de uma vez.
3. Na tela inicial do Hazuni, toque em **Definir como tela inicial**. Nas configurações Samsung, selecione **Hazuni Secret** como app de início padrão e confirme.
4. Toque em **Área privada · exigir PIN**, informe o PIN e abra o aplicativo bancário desejado. O banco continuará pedindo a senha que você já usa.

Para voltar ao launcher Samsung, abra **Configurações > Aplicativos > Escolher aplicativos padrão > App de início** e selecione **One UI Home**. Os ícones selecionados poderão voltar a aparecer.

### Testes necessários

O build não substitui testes no aparelho real. Confirme no Galaxy que a tela inicial padrão foi alterada, que os aplicativos selecionados sumiram da gaveta do Hazuni, que aparecem após informar o PIN e que continuam pedindo a senha normal do banco.

## Prévia web

A interface React/Vite continua disponível para visualizar o design, mas não conecta ao PIN ou à lista de apps nativa.

```bash
npm ci
npm run dev
npm run build
```

## Publicar a prévia web na Vercel

Importe `Fabyyac/hazunisecret`, selecione Vite, use `npm run build` como comando de build e `dist` como diretório de saída. A publicação web não gera nem atualiza o APK Android.
