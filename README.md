# La Llastra AI Guest Assistant

An AI-powered customer service agent and API for **Hotel Rural La Llastra** and **Apartamentos La Llastra de Garaña**. The project aims to help guests get reliable answers, find relevant accommodation information, and interact with booking services through a conversational interface.

> **Project status:** Early development. The repository currently contains a minimal Spring Boot application. The Angular client, AI features, integrations, and Kubernetes deployment are planned and are not yet implemented.

## What it will do

- Answer guest questions about the hotel and apartments using information from a curated knowledge base.
- Ground responses in that content with retrieval-augmented generation (RAG), helping keep answers relevant and factual.
- Connect to booking services, including Mister Plan and Booking, through MCP (Model Context Protocol) integrations.
- Expose backend capabilities through an API and a web chat experience.

## Architecture and technology

- **Backend:** Java 25 and Spring Boot, with Spring AI for AI capabilities.
- **Frontend:** Angular (planned).
- **Architecture:** Hexagonal Architecture to keep domain logic independent of frameworks and external systems, applying SOLID principles.
- **AI and knowledge:** RAG over accommodation information, with model and retrieval integrations managed by the backend.
- **External services:** MCP-based integrations for Mister Plan and Booking (planned).
- **Deployment:** Kubernetes (planned).
- **Development process:** Spec-Driven Development using Spec-Kit.

The backend is being structured so that web/API, AI, persistence, and external-service adapters can evolve without coupling the core domain to any one provider.

## Repository layout

```text
.
├── .specify/       # Spec-Kit templates, scripts, and workflow configuration
├── src/
│   ├── main/       # Spring Boot application and configuration
│   └── test/       # Backend tests
├── pom.xml         # Maven project configuration
└── README.md
```

## Getting started

### Prerequisites

- Java 25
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

The application currently starts as a minimal Spring Boot service; guest-facing endpoints and chat functionality are not yet available.

### Run tests

```powershell
.\mvnw.cmd test
```

Use `./mvnw test` on macOS or Linux.

### GitHub Actions CI

The `CI - Java` workflow runs on pushes to `main` and `develop`, pull requests
targeting either branch, and manual dispatches. It validates Maven tests, CodeQL
SAST, Java dependency vulnerabilities, and the Docker image.

### AWS application deployment

The manual `Deploy - Development` workflow builds the Docker image, publishes
an immutable commit-tagged image to ECR, creates the Kubernetes Secret and
ConfigMap, applies the application manifests, and waits for the deployment
rollout. It is intentionally manual until the production database settings
are configured.

Before running it, configure these additional secrets in the `Development`
environment:

- `DATABASE_URL`: JDBC URL such as `jdbc:postgresql://<host>:5432/lallastra`
- `DATABASE_USERNAME`

`DATABASE_PASSWORD` and `OPENAI_API_KEY` are also required. The application
requires PostgreSQL with the `pgvector` extension; do not use `localhost` for
`DATABASE_URL` from Kubernetes.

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
