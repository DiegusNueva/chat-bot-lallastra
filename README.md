# La Llastra AI Guest Assistant

An AI-powered customer service agent and API for **Hotel Rural La Llastra** and **Apartamentos La Llastra de Garaña**. The project aims to help guests get reliable answers, find relevant accommodation information, and interact with booking services through a conversational interface.

> **Project status:** v2.0.0 guest-information catalog implemented on `develop`. The development environment is deployed on AWS EKS; promotion to `main` remains gated by CI and deployment validation.

## What it will do

- Answer guest questions about the hotel and apartments using information from a curated knowledge base.
- Ground responses in that content with retrieval-augmented generation (RAG), helping keep answers relevant and factual.
- Connect to booking services, including Mister Plan and Booking, through MCP (Model Context Protocol) integrations.
- Expose backend capabilities through an API and a web chat experience.

## Architecture and technology

- **Backend:** Java 25 and Spring Boot, with Spring AI for AI capabilities.
- **Frontend:** Angular 22 standalone application with signals.
- **Architecture:** Hexagonal Architecture to keep domain logic independent of frameworks and external systems, applying SOLID principles.
- **AI and knowledge:** RAG over accommodation information, with model and retrieval integrations managed by the backend.
- **External services:** MCP-based integrations for Mister Plan and Booking (planned).
- **Deployment:** Kubernetes on AWS EKS with Traefik and Amazon RDS PostgreSQL.
- **Development process:** Spec-Driven Development using Spec-Kit.

The backend is being structured so that web/API, AI, persistence, and external-service adapters can evolve without coupling the core domain to any one provider.

## Repository layout

```text
.
├── .specify/       # Spec-Kit templates, scripts, and workflow configuration
├── src/
│   ├── main/       # Spring Boot application and configuration
│   └── test/       # Backend tests
├── frontend/       # Angular chat client
├── deploy/k8s/     # Kubernetes manifests
├── pom.xml         # Maven project configuration
└── README.md
```

## Getting started

### Prerequisites

- Java 25
- Node.js 24.15 or newer
- No separate Maven installation is needed; the project includes the Maven Wrapper.

### Run the backend

On Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS or Linux:

```bash
./mvnw spring-boot:run
```

The backend exposes the guest chat API on `/api/v1/chat`.

### Guest information catalog v2.0.0

The versioned PostgreSQL catalog provides grounded Spanish and English answers
for minimum stays, pet rules, smoking restrictions, check-in/check-out, breakfast, late arrival,
internet, parking, transport, restaurants, beaches and nearby attractions.
Known answers are attributed as `property-catalog`; the public route remains
`/api/v1/chat`. Hotel arrival after 20:00 is qualified as requiring contact
with the establishment and is never presented as guaranteed.

Date-based price questions use the configured seasonal calendar and return the nightly
base rate, extra-bed or occupancy supplements, the subtotal without VAT, the configured VAT,
and the final price including VAT. A complete request such as “Queremos ir a La Aldea del
3 de agosto al 17 con una cama supletoria” infers the next upcoming year when it is omitted
and keeps the extra-bed supplement separate in the calculation.

Requests expressed only as a number of nights require check-in and check-out dates so the backend
can resolve each night's season from the configured database calendar. The guest does not need to
state the season: Spring Boot applies the matching catalog rates automatically, returns the
subtotal without VAT, VAT and final price, and warns when the requested duration does not meet the
catalog minimum stay. If the dates are missing, the assistant asks for them instead of choosing a
tariff arbitrarily.

### Active catalog inventory (V12/V13)

Flyway migration V12 removes the Golpeceri apartment and Rosa room from the active catalog,
including their rates, configurations and reservation-channel policies. They must not appear
in catalog evidence, reservation guidance or clarification lists. Historical migrations keep
their original seed data for migration reproducibility; the current runtime catalog is the
source of truth. V13 corrects the active capacity of El Corral to four guests.

### Run the frontend

From `frontend/`:

```powershell
npm install
npm start
```

The Angular development server runs on `http://localhost:4200` and proxies
`/api` requests to the backend on `http://localhost:8080`.

### Run tests

```powershell
.\mvnw.cmd test
```

Use `./mvnw test` on macOS or Linux.

Focused v2.0.0 checks can be run with:

```powershell
.\mvnw.cmd -Dtest=SpringAiIntentClassificationAdapterTest,AnswerKnowledgeQuestionUseCaseTest,PropertyCatalogAdapterTest,ChatControllerIntegrationTest test
```

### GitHub Actions CI

The `CI - Java` workflow runs on pushes to `main` and `develop`, pull requests
targeting either branch, and manual dispatches. It validates Maven tests,
Angular tests/builds, CodeQL SAST, dependency vulnerabilities, and both Docker
images.

### AWS application deployment

The manual `Deploy - Development` workflow builds and publishes immutable
commit-tagged images for the Spring Boot API and Angular frontend to ECR,
creates the Kubernetes Secret and ConfigMap, applies the manifests, and waits
for both rollouts. The same Traefik endpoint serves Angular at `/` and routes
`/api` and `/actuator` to Spring Boot. Development is exposed at
`https://dev.chatbotlallastra.es`; production will use its own domain and
HTTPS configuration later.

Before running it, configure these additional secrets in the `Development`
environment:

- `DATABASE_URL`: JDBC URL such as `jdbc:postgresql://<host>:5432/lallastra`
- `DATABASE_USERNAME`

`DATABASE_PASSWORD`, `OPENAI_API_KEY`, `DEV_TLS_CERTIFICATE` and
`DEV_TLS_PRIVATE_KEY` are also required. The application requires PostgreSQL
with the `pgvector` extension; do not use `localhost` for `DATABASE_URL` from
Kubernetes.

### AWS infrastructure provisioning

The manual `Provision AWS Infrastructure` workflow targets the `Development`
environment and can create or destroy the ECR/EKS resources. The IAM identity
used by `AWS_ACCESS_KEY_ID` must allow the EKS managed node group service-linked
role to be inspected or created:

```json
{
  "Effect": "Allow",
  "Action": "iam:GetRole",
  "Resource": "arn:aws:iam::<ACCOUNT_ID>:role/aws-service-role/eks-nodegroup.amazonaws.com/AWSServiceRoleForAmazonEKSNodegroup"
},
{
  "Effect": "Allow",
  "Action": "iam:CreateServiceLinkedRole",
  "Resource": "*",
  "Condition": {
    "StringLike": {
      "iam:AWSServiceName": "eks-nodegroup.amazonaws.com"
    }
  }
}
```

The identity also needs `iam:PassRole` for the `lallastra-dev-cluster-role`
and `lallastra-dev-node-role` roles. If provisioning fails during
`CreateNodegroup` with a missing `iam:GetRole` permission, update the IAM
policy and rerun the workflow with `action: create`; existing resources are
validated and reused.

## Spec-Driven Development

Feature work follows a specification-first workflow: define the user need, clarify requirements, create a technical plan and task list, then implement and validate the work. Spec-Kit configuration and templates are in `.specify/`, with project skills in `.github/skills/`.

## Project goals

Build a maintainable, testable assistant that provides useful guest support while keeping answers grounded in trusted accommodation information. External booking systems and AI providers should remain behind clear boundaries, so they can be changed without rewriting the domain.
