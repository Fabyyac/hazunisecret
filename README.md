# HAZUNI SECRET

Interface web responsiva para o projeto pessoal HAZUNI SECRET. Esta primeira versão apresenta a identidade visual, navegação inicial e suporte PWA básico.

> **Importante:** esta versão é apenas a interface. PIN, biometria, Android Keystore, launcher e gerenciamento de aplicativos ainda não estão implementados. Não use esta prévia para proteger aplicativos ou dados reais.

## Requisitos

- Node.js 20 ou superior
- npm

## Executar localmente

```bash
git clone https://github.com/Fabyyac/hazunisecret.git
cd hazunisecret
npm ci
npm run dev
```

Abra no navegador o endereço local mostrado pelo Vite (normalmente `http://localhost:5173`).

## Verificar a versão de produção

```bash
npm run build
npm run preview
```

O build de produção é gerado em `dist/`. O comando `preview` disponibiliza essa versão localmente para teste.

## Publicar na Vercel

1. Importe `Fabyyac/hazunisecret` na Vercel.
2. Selecione **Vite** como framework (ou mantenha a detecção automática).
3. Configure o comando de build como `npm run build` e a pasta de saída como `dist`.
4. Publique. Não são necessárias variáveis de ambiente para esta interface.

## O que está disponível

- Tela inicial com a identidade visual e a logo do projeto.
- Navegação entre Início, Área privada e Segurança.
- Layout responsivo com áreas seguras para as barras do celular.
- Manifest e service worker para suporte PWA básico.
- Avisos explícitos para funcionalidades que dependem do aplicativo Android nativo.

## O que ainda não está disponível

- Cadastro ou validação de PIN.
- Autenticação biométrica.
- Integração com Android Keystore.
- Seleção, ocultação ou abertura de aplicativos instalados.
- Launcher Android e geração de APK.

Um aplicativo Android comum não pode ocultar outros aplicativos. As funcionalidades de segurança e gerenciamento descritas no projeto exigem desenvolvimento e testes do componente Android nativo em um aparelho real. A interface atual não clona, modifica nem acessa aplicativos bancários.

## Estrutura

```text
public/    Logo, manifest e service worker
src/       Interface React, estilos e ponto de entrada
```

## Tecnologias

- React e TypeScript
- Vite
- CSS responsivo
- PWA (manifest e service worker)
