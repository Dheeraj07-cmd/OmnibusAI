# OmnibusAI — Enterprise Unified AI Workspace & Productivity Suite

<div align="center">

![OmnibusAI Logo](frontend/omnibusAIfrontend/public/omnibus-logo.png)

**A full-stack, enterprise-grade AI productivity platform combining multi-model conversational intelligence, RAG document knowledge bases, interactive code copilot, rich document co-writing, and live usage analytics.**

[![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring_AI-1.1.8-6DB33F?logo=spring&logoColor=white)](https://spring.io/projects/spring-ai)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)](https://www.oracle.com/java/)
[![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)](https://react.dev/)
[![Vite](https://img.shields.io/badge/Vite-8-646CFF?logo=vite&logoColor=white)](https://vitejs.dev/)
[![Tailwind CSS v4](https://img.shields.io/badge/Tailwind_CSS-v4-06B6D4?logo=tailwindcss&logoColor=white)](https://tailwindcss.com/)
[![Docker](https://img.shields.io/badge/Docker-Enabled-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

</div>

---

## 📖 Table of Contents

- [Overview & Vision](#-overview--vision)
- [Project Scope](#-project-scope)
- [Key Features & Modules](#-key-features--modules)
  - [1. Real-Time Multi-Model AI Chat](#1-real-time-multi-model-ai-chat)
  - [2. Intelligent Code Workspace & Copilot](#2-intelligent-code-workspace--copilot)
  - [3. Collaborative AI Documents](#3-collaborative-ai-documents)
  - [4. File Intelligence & RAG Knowledge Base](#4-file-intelligence--rag-knowledge-base)
  - [5. Deep Research Engine](#5-deep-research-engine)
  - [6. Curated Prompt Library](#6-curated-prompt-library)
  - [7. Real-Time Token & Usage Analytics](#7-real-time-token--usage-analytics)
  - [8. Enterprise Security & Account Settings](#8-enterprise-security--account-settings)
- [System Architecture](#-system-architecture)
- [Technology Stack](#-technology-stack)
- [Project Directory Structure](#-project-directory-structure)
- [Getting Started](#-getting-started)
  - [Prerequisites](#prerequisites)
  - [Environment Variables Configuration](#environment-variables-configuration)
  - [Backend Setup (Spring Boot)](#backend-setup-spring-boot)
  - [Frontend Setup (React + Vite)](#frontend-setup-react--vite)
- [Docker & Containerized Deployment](#-docker--containerized-deployment)
- [REST API Reference](#-rest-api-reference)
- [License](#-license)

---

## 🌟 Overview & Vision

**OmnibusAI** addresses the fragmentation of modern AI tooling. Instead of juggling separate subscriptions and disjointed apps for chatbots, code generation, document authoring, research synthesis, and PDF querying, OmnibusAI unifies them into a single, high-performance, enterprise-grade AI workspace.

Built with a **Java 21 / Spring Boot 3.5** backend leveraging **Spring AI** and reactive **Spring WebFlux Server-Sent Events (SSE)**, paired with a sleek **React 19 / Vite** frontend using **Monaco Editor**, **Tailwind CSS v4**, and **Framer Motion**, OmnibusAI delivers instant streaming responses, vector-based file search, and role-secured cloud storage.

---

## 🎯 Project Scope

The project encompasses both client-side and server-side systems:

```
                                  OmnibusAI Scope
 ┌───────────────────────────────────────┬───────────────────────────────────────┐
 │            Frontend Scope             │             Backend Scope             │
 ├───────────────────────────────────────┼───────────────────────────────────────┤
 │ • Responsive React 19 SPA interface   │ • Spring Boot 3.5 + Java 21 runtime   │
 │ • Token-by-token typewriter streaming │ • Reactive WebFlux SSE event streaming│
 │ • Embedded Monaco Code Editor         │ • Spring AI multi-provider client     │
 │ • Tiptap / Markdown document composer │ • Apache Tika document parsing engine │
 │ • Drag-and-drop file upload interface │ • Gemini Embeddings + Vector retrieval│
 │ • Interactive Recharts data analytics │ • Cloudinary asset storage & delivery │
 │ • Zustand client state & auth session │ • TOTP 2FA + ZXing QR code generator  │
 │ • Dark/Light theme switching          │ • Spring Security + JJWT stateless RBAC│
 └───────────────────────────────────────┴───────────────────────────────────────┘
```

---

## 🚀 Key Features & Modules

### 1. Real-Time Multi-Model AI Chat
- **Reactive Streaming**: Token-by-token streaming powered by Spring WebFlux (`Flux<String>`) over Server-Sent Events (SSE).
- **Model Switching**: Flexible model selection supporting Google Gemini (Flash, Pro), Meta Llama 3 (via Groq), and DeepSeek Coder.
- **Thread & History Management**: Full conversation persistence, chat renaming, per-thread message isolation, and sidebar navigation.
- **Markdown & Code Highlighting**: Syntax-highlighted code blocks with instant copy-to-clipboard functionality.

### 2. Intelligent Code Workspace & Copilot
- **Integrated Monaco Editor**: The same editor engine powering VS Code embedded directly in your browser.
- **Multi-Language Support**: Javascript, TypeScript, Python, Java, SQL, HTML, and more.
- **AI Code Transformation**: Natural-language instructions to generate, refactor, optimize, debug, or comment code.
- **Clean Output Pipeline**: Automatically extracts pure executable code without markdown wrappers, featuring smooth typewriter-style code injection.

### 3. Collaborative AI Documents
- **AI Co-Writer**: Built-in AI assistant to draft, expand, rewrite, summarize, or translate document text in place.
- **Rich Markdown Formatting**: Clean, Notion-like distraction-free editing environment.
- **Document Management**: Auto-saving, user-isolated CRUD operations, and ownership security validation.

### 4. File Intelligence & RAG Knowledge Base
- **Document Ingestion**: Upload PDFs, DOCX, text files, and images.
- **Apache Tika Parsing**: Extracts structured text across diverse file formats automatically.
- **Token Chunking & Vectorization**: Chunks text via `TokenTextSplitter` and computes dense semantic vectors via Google Gemini Native Embeddings API.
- **Context-Grounded Q&A**: Uses cosine similarity to perform semantic retrieval and inject relevant document context into the model prompt, citing evidence strictly from uploaded knowledge.
- **Cloudinary Storage**: Permanent, secure cloud file hosting with user-specific namespaces.

### 5. Deep Research Engine
- **Perplexity-Style Synthesis**: Conducts structured, in-depth technical investigations on arbitrary queries.
- **Fact Citation**: Automatically structures reports with executive summaries, deep dives, and bibliographic references (`## Sources`).
- **Reactive SSE Streaming**: Delivers fast, structured research chunks as they are generated.

### 6. Curated Prompt Library
- **Pre-loaded System Templates**: Out-of-the-box prompts for Senior SQL Generation, Google-standard XYZ Resume Bullet Rewriting, SaaS B2B Outreach, and Feynman Technique Explanations.
- **Custom User Prompts**: Save, categorize, and tag custom prompts for instant reuse across chat sessions.

### 7. Real-Time Token & Usage Analytics
- **Live Consumption Tracking**: Measures exact prompt and completion tokens across every AI operation.
- **Visual Analytics**: Interactive 7-day token consumption charts and module call distributions built with Recharts.
- **Audit Logging**: Comprehensive activity timeline tracking user actions, modules accessed, and execution status.

### 8. Enterprise Security & Account Settings
- **Stateless JWT Authentication**: Secure, bearer-token authorization with configurable token lifetimes.
- **Two-Factor Authentication (2FA / TOTP)**: Integrated Google Authenticator setup with dynamic QR code generation via ZXing.
- **Profile & Avatar Management**: Custom avatar upload with Cloudinary and real-time profile synchronization.
- **Password Management & Theme Preferences**: Password changes with BCrypt hashing, and dark/light mode toggle.

---

## 🏗 System Architecture

```mermaid
flowchart TD
    subgraph Client["Frontend Layer (React 19 + Vite)"]
        UI["UI Components (Tailwind v4 / Radix)"]
        Zustand["State Store (Auth / Chat / Prompts)"]
        Monaco["Monaco Code Editor"]
        SSE_Client["SSE Event Stream Reader"]
    end

    subgraph Gateway["Security & Controller Layer"]
        CORS["CORS & WebSecurity Config"]
        JWT["JwtAuthenticationFilter"]
        Controllers["Spring REST Controllers (Chat, Code, Docs, Files, Research)"]
    end

    subgraph Service["Business Logic & AI Services"]
        ChatClient["Spring AI ChatClient"]
        Tika["Apache Tika Document Reader"]
        Embedder["Gemini Native Embeddings Engine"]
        VectorMem["In-Memory Vector Store (Cosine Similarity)"]
        AuthSvc["AuthService & TOTP 2FA"]
        CloudinarySvc["Cloudinary Media Service"]
        AnalyticsSvc["Analytics Logging Service"]
    end

    subgraph External["External Services & Datastores"]
        MySQL[("MySQL 8.0 Database")]
        OpenAI["OpenAI API / Compatible Endpoints"]
        Gemini["Google Gemini API"]
        Cloudinary["Cloudinary CDN"]
    end

    UI --> Zustand
    UI --> SSE_Client
    SSE_Client -->|HTTP / SSE Stream| Controllers
    Controllers --> JWT --> CORS
    Controllers --> ChatClient
    Controllers --> AuthSvc
    Controllers --> CloudinarySvc
    Controllers --> AnalyticsSvc
    
    Controllers -->|Upload File| Tika
    Tika -->|Text Chunks| Embedder
    Embedder -->|Vectors| VectorMem
    VectorMem -->|Top-K Context| ChatClient

    ChatClient --> OpenAI
    Embedder --> Gemini
    CloudinarySvc --> Cloudinary
    AuthSvc --> MySQL
    AnalyticsSvc --> MySQL
```

---

## 💻 Technology Stack

### Backend
| Technology | Version | Purpose |
| :--- | :--- | :--- |
| **Java** | 21 (LTS) | Modern Java runtime with virtual threads & records |
| **Spring Boot** | 3.5.15 | Core application framework & dependency injection |
| **Spring AI** | 1.1.8 | Unified abstraction for AI models, prompts & RAG |
| **Spring WebFlux** | Included | Reactive streams (`Flux`) for Server-Sent Events |
| **Spring Data JPA** | Included | ORM repository layer over Hibernate |
| **MySQL Connector** | 8.x | Relational database driver |
| **Spring Security** | Included | Stateless security, authorization & RBAC |
| **JJWT** | 0.11.5 | JSON Web Token encoding and verification |
| **Apache Tika** | Spring AI Tika | Multi-format document text extraction |
| **GoogleAuth & ZXing** | 1.5.0 / 3.5.3 | TOTP Two-Factor Authentication & QR generation |
| **Cloudinary Java SDK**| 1.36.0 | Media and document asset management |
| **Spring Actuator** | Included | Health probes and production metrics |

### Frontend
| Technology | Version | Purpose |
| :--- | :--- | :--- |
| **React** | 19.2.6 | UI component library |
| **Vite** | 8.0.12 | Ultra-fast build tool and development server |
| **Tailwind CSS** | 4.3.1 | Utility-first styling with modern CSS engine |
| **Monaco Editor** | 4.7.0 | In-browser VS Code editing experience |
| **Tiptap** | 3.27.1 | Extensible headless rich text editor framework |
| **Zustand** | 5.0.14 | Minimalist, robust client state management |
| **Framer Motion** | 12.40.0 | Fluid UI transitions and micro-animations |
| **Recharts** | 3.8.1 | Declarative charting library for token metrics |
| **React Router** | 7.18.0 | Declarative client-side routing & route guards |
| **Axios** | 1.18.0 | Promise-based HTTP client for REST endpoints |

---

## 📁 Project Directory Structure

```
OmnibusAI/
├── .github/                       # Modernization scripts and CI hooks
├── backend/                       # Spring Boot backend application
│   └── omnibusAIbackend/
│       ├── .mvn/                  # Maven wrapper directory
│       ├── src/
│       │   ├── main/
│       │   │   ├── java/com/dheeraj/omnibusAIbackend/
│       │   │   │   ├── config/    # Security, CORS, Cloudinary, Prompt seeding
│       │   │   │   ├── controller/# REST & SSE Streaming Controllers
│       │   │   │   ├── dto/       # Data Transfer Objects
│       │   │   │   ├── entity/    # JPA Database Entities
│       │   │   │   ├── repository/# JPA Database Repositories
│       │   │   │   ├── security/  # JWT Filters & Authentication Providers
│       │   │   │   └── service/   # Business logic, Cloudinary, RAG & Analytics
│       │   │   └── resources/
│       │   │       └── application.yaml # Spring Boot configurations
│       │   └── test/              # Unit & Integration tests
│       ├── Dockerfile             # Multi-stage Eclipse Temurin 21 Dockerfile
│       └── pom.xml                # Maven project object model
├── frontend/                      # React SPA application
│   └── omnibusAIfrontend/
│       ├── public/                # Static assets and application icons
│       ├── src/
│       │   ├── components/        # Modals, Theme toggles, Layout & UI primitives
│       │   ├── lib/               # Axios client, model catalogs & utility helpers
│       │   ├── pages/             # Route views (Chat, Code, Docs, Files, Analytics)
│       │   ├── store/             # Zustand persistent state stores
│       │   ├── App.jsx            # Router and authentication route gates
│       │   └── main.jsx           # Application entrypoint
│       ├── Dockerfile             # Multi-stage Node + Nginx Dockerfile
│       ├── nginx.conf             # Nginx reverse proxy & SPA routing config
│       ├── package.json           # Frontend dependencies & scripts
│       └── vite.config.js         # Vite configuration
├── docker-compose.yml             # Container orchestration config
├── LICENSE                        # Project license
└── README.md                      # Project documentation
```

---

## 🛠 Getting Started

### Prerequisites
- **Java**: OpenJDK 21 or higher installed
- **Maven**: 3.9+ (or use the included `./mvnw`)
- **Node.js**: 20.x or higher with npm
- **Database**: MySQL 8.0+ running locally or in Docker
- **API Keys**:
  - OpenAI API Key (or OpenAI-compatible API base URL)
  - Google Gemini API Key
  - Cloudinary credentials (Cloud Name, API Key, API Secret)

---

### Environment Variables Configuration

Create a `.env` file in the project root or configure your system environment variables with the following keys:

```ini
# Database Configuration
MYSQL_URI=jdbc:mysql://localhost:3306/omnibusai?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC
MYSQL_USERNAME=root
MYSQL_PASSWORD=your_mysql_password

# Server & Security
PORT=8080
JWT_SECRET=your_super_secret_hex_key_at_least_256_bits_long
JWT_EXPIRATION=86400000

# OpenAI / Compatible LLM
OPENAI_BASE_URI=https://api.openai.com
OPENAI_API_KEY=your_openai_api_key
OPENAI_MODEL=gpt-4o-mini

# Google Gemini (Embeddings & Inference)
GEMINI_BASE_URI=https://generativelanguage.googleapis.com/v1beta
GEMINI_API_KEY=your_gemini_api_key
GEMINI_MODEL=models/text-embedding-004

# Cloudinary Storage
CLOUDINARY_CLOUD_NAME=your_cloudinary_cloud_name
CLOUDINARY_API_KEY=your_cloudinary_api_key
CLOUDINARY_API_SECRET=your_cloudinary_api_secret

# Google OAuth
GOOGLE_CLIENT_ID=your_google_oauth_client_id.apps.googleusercontent.com
VITE_GOOGLE_CLIENT_ID=your_google_oauth_client_id.apps.googleusercontent.com

# Email / Password Reset Service (Brevo / SMTP)
BREVO_API_KEY=your_brevo_api_key
BREVO_SENDER_EMAIL=your_sender_email@domain.com
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=your_email@gmail.com
SMTP_PASSWORD=your_app_password

# Frontend Client Environment (Vite)
VITE_API_URL=http://localhost:8080/api
FRONTEND_URL=http://localhost:5173
```

---

### Backend Setup (Spring Boot)

1. **Navigate to the backend project**:
   ```bash
   cd backend/omnibusAIbackend
   ```

2. **Verify MySQL is running** and matches the database connection URL in `application.yaml` or `.env`.

3. **Build the application**:
   ```bash
   ./mvnw clean package -DskipTests
   ```
   *(On Windows Command Prompt or PowerShell, use `mvnw.cmd`)*

4. **Run the backend**:
   ```bash
   ./mvnw spring-boot:run
   ```
   The backend will start at `http://localhost:8080`.

---

### Frontend Setup (React + Vite)

1. **Navigate to the frontend project**:
   ```bash
   cd frontend/omnibusAIfrontend
   ```

2. **Install node dependencies**:
   ```bash
   npm install
   ```

3. **Start the development server**:
   ```bash
   npm run dev
   ```
   The frontend will be available at `http://localhost:5173`.

---

## 🐳 Docker & Containerized Deployment

OmnibusAI provides production-grade multi-stage Dockerfiles and a `docker-compose.yml` for unified local or production orchestration.

### Launch with Docker Compose

1. **Ensure your `.env` file** exists in the root directory containing all required variables.
2. **Build and start the containers**:
   ```bash
   docker compose up --build -d
   ```
3. **Verify running containers**:
   ```bash
   docker compose ps
   ```

| Container | Service | Host Port | Internal Port | Health Check |
| :--- | :--- | :--- | :--- | :--- |
| `omnibus-backend` | Spring Boot 21 | `8080` | `8080` | `curl http://localhost:8080/actuator/health` |
| `omnibusAI-frontend`| Nginx Alpine | `3000` | `80` | Depends on Backend healthy |

Access the complete running stack at:
- **Web Application**: `http://localhost:3000`
- **Backend API**: `http://localhost:8080`
- **Health Check**: `http://localhost:8080/actuator/health`

---

## 📡 REST API Reference

### Authentication & Users (`/api/auth`, `/api/user`)
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Register a new user account | Public |
| `POST` | `/api/auth/login` | Authenticate and obtain JWT token | Public |
| `POST` | `/api/auth/verify-2fa` | Complete login with TOTP code | Public |
| `GET` | `/api/user/me` | Fetch authenticated user profile | Bearer Token |
| `PUT` | `/api/user/profile` | Update profile information | Bearer Token |
| `POST` | `/api/user/avatar` | Upload and persist profile avatar | Bearer Token |
| `PUT` | `/api/user/password` | Change user password | Bearer Token |

### AI Streaming & Workspace (`/api/chat`, `/api/code`, `/api/research`)
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/chat/stream?message={msg}&model={model}` | Stream token-by-token chat response (SSE) | Bearer Token |
| `POST` | `/api/code/assist` | Execute code generation or refactoring | Bearer Token |
| `GET` | `/api/research/stream?query={q}` | Stream deep research report with citations (SSE) | Bearer Token |

### Document Intelligence & Files (`/api/documents`, `/api/files`)
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/documents` | List all user documents | Bearer Token |
| `POST` | `/api/documents` | Create or update a document | Bearer Token |
| `DELETE`| `/api/documents/{id}` | Delete a document | Bearer Token |
| `POST` | `/api/documents/ai/assist` | AI writing assistant stream for document text | Bearer Token |
| `GET` | `/api/files` | List all uploaded files | Bearer Token |
| `POST` | `/api/files/upload` | Upload, parse with Tika & vectorize file for RAG | Bearer Token |
| `GET` | `/api/files/chat/stream?query={q}` | Stream Q&A answers grounded on uploaded files (RAG) | Bearer Token |

### Analytics & Metadata (`/api/analytics`, `/api/dashboard`, `/api/prompts`, `/api/bookmarks`)
| Method | Endpoint | Description | Auth Required |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/analytics` | Fetch 7-day token trends and module metrics | Bearer Token |
| `GET` | `/api/dashboard/stats` | Fetch aggregate count statistics | Bearer Token |
| `GET` | `/api/prompts` | Get system templates and user prompts | Bearer Token |
| `POST` | `/api/prompts` | Save a new prompt template | Bearer Token |
| `DELETE`| `/api/prompts/{id}` | Delete a custom prompt template | Bearer Token |
| `GET` | `/api/bookmarks` | Fetch saved resource bookmarks | Bearer Token |
| `POST` | `/api/bookmarks` | Save a new bookmark | Bearer Token |
| `DELETE`| `/api/bookmarks/{id}` | Delete a bookmark | Bearer Token |

---

## 📄 License

This project is licensed under the terms of the [MIT License](LICENSE).
