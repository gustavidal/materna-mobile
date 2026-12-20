<div align="center">

<img src="app/src/main/res/drawable/ic_materna_logo_sem_fundo.png" alt="Materna" width="180">

# Materna

### Conectando doadoras de leite humano ao cuidado que salva vidas

> Parte do ecossistema [Materna — Projeto Integrador](https://github.com/gustavidal/tcc-ds), desenvolvido pela equipe TechBridge no SENAI Jandira.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=android&logoColor=white)](https://developer.android.com/compose)
[![Android](https://img.shields.io/badge/Android-API%2027%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![License](https://img.shields.io/badge/license-a%20definir-lightgrey)](#licença)

</div>

---

## Sobre o projeto

O **Materna** é um aplicativo Android que apoia doadoras de leite humano em toda a jornada de doação. A plataforma reúne cadastro, autenticação, localização de bancos e instituições, agendamento de coleta, acompanhamento de etapas, envio de documentos e orientações educativas em uma experiência simples e acessível.

O projeto foi desenvolvido com **Kotlin** e **Jetpack Compose**, seguindo uma arquitetura organizada em telas, componentes, ViewModels, serviços e dados locais.

## Funcionalidades

- Cadastro completo da doadora em etapas
- Login, recuperação e redefinição de senha
- Confirmação de conta por código
- Onboarding e orientações sobre doação
- Perfil e edição de dados pessoais
- Mapa e busca de bancos de leite próximos
- Campanhas, serviços e instituições próximas
- Agendamento presencial ou domiciliar
- Consulta e cancelamento de agendamentos
- Jornada de doação com acompanhamento por etapas
- Upload e acompanhamento de documentos
- Persistência local com Room
- Gerenciamento de sessão e navegação entre estados da jornada

## Tecnologias

| Categoria | Tecnologias |
| --- | --- |
| Linguagem | Kotlin |
| Interface | Jetpack Compose, Material 3 |
| Navegação | Navigation Compose |
| Arquitetura | MVVM, ViewModels, LiveData |
| Rede | Retrofit, OkHttp, Gson |
| Banco local | Room |
| Mapas | OSMDroid, OSRM |
| Imagens | Coil |
| Dados externos | ViaCEP, Cloudinary |
| Build | Gradle Kotlin DSL, KSP |

## Pré-requisitos

- Android Studio com SDK atualizado
- JDK 11 ou superior
- Android SDK `compileSdk` 36
- Emulador ou dispositivo com Android 8.1+ (API 27)
- API Materna disponível para autenticação e operações do aplicativo

## Como executar

1. Clone o repositório:

```bash
git clone https://github.com/gustavidal/materna-mobile.git
cd materna-mobile
```

2. Abra a pasta `materna-mobile` no Android Studio.

3. Aguarde a sincronização do Gradle.

4. Execute o aplicativo em um emulador ou dispositivo físico:

```bash
./gradlew assembleDebug
```

O APK será gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## Configuração da API

A URL da API Materna está centralizada em:

```text
app/src/main/java/com/techbridge/materna/services/materna/MaternaRetrofitFactory.kt
```

Por padrão, o projeto utiliza:

```kotlin
private val _baseUrl = "http://127.0.0.1:9090/v1/materna/"
```

Atualize o valor conforme o ambiente:

- **Emulador Android:** `http://10.0.2.2:9090/v1/materna/`
- **Dispositivo físico:** use o endereço IP da máquina na rede local
- **Ambiente remoto:** use a URL HTTPS disponibilizada pela API

Também são utilizadas integrações externas para CEP, rotas e armazenamento de imagens:

- **ViaCEP:** consulta de endereço
- **OSRM:** cálculo de rotas
- **Cloudinary:** upload de fotos e documentos

## Estrutura do projeto

```text
app/src/main/java/com/techbridge/materna/
├── components/       # Componentes reutilizáveis da interface
├── data/             # Entidades, DAOs e banco local Room
├── models/           # Requisições e respostas da API
├── screens/          # Telas organizadas por funcionalidade
├── services/         # Integrações HTTP e configuração Retrofit
├── session/          # Sessão e eventos de autenticação
├── ui/theme/         # Tema, cores e tipografia
└── utils/            # Validação e formatação
```

## Experiência da jornada

O fluxo principal acompanha a doadora desde o primeiro contato até a conclusão da doação:

```text
Onboarding → Cadastro → Login → Dashboard
                                      ↓
                    Escolha do banco de leite
                                      ↓
                         Jornada de doação
                                      ↓
        Etapas → Documentos → Agendamento → Conclusão
```

## Testes

Execute os testes locais com:

```bash
./gradlew test
```

Para executar os testes instrumentados em um dispositivo conectado:

```bash
./gradlew connectedAndroidTest
```

## Qualidade e colaboração

Antes de enviar uma alteração, execute:

```bash
./gradlew lintDebug
./gradlew test
```

Sugestões de contribuição:

1. Crie uma branch a partir da `main`
2. Implemente a alteração com foco e testes
3. Execute lint e testes locais
4. Abra um Pull Request descrevendo motivação e impacto

## Licença

Este repositório ainda não possui uma licença definida.

---

<div align="center">

**Materna** — tecnologia a serviço do cuidado e da solidariedade.

</div>
