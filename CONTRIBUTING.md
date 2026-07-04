# Contributing to SwiftPay

Thank you for your interest in contributing to SwiftPay! This document provides guidelines for contributing to the project.

## Code of Conduct

- Be respectful and inclusive
- Provide constructive feedback
- Focus on what is best for the community
- Show empathy towards other community members

## Getting Started

### Prerequisites

- Java 21
- Maven 3.9+
- Docker & Docker Compose
- kubectl (for Kubernetes deployment)

### Setting Up Development Environment

1. Fork the repository
2. Clone your fork:
   ```bash
   git clone https://github.com/your-username/swiftpay.git
   cd swiftpay
   ```

3. Start infrastructure services:
   ```bash
   docker-compose up -d postgres redis zookeeper kafka
   ```

4. Build the project:
   ```bash
   mvn clean install
   ```

5. Run the services:
   ```bash
   # Transaction Gateway
   cd transaction-gateway
   mvn spring-boot:run

   # Ledger Service (in another terminal)
   cd ledger-service
   mvn spring-boot:run

   # Analytics Worker (in another terminal)
   cd analytics-worker
   mvn spring-boot:run
   ```

## Development Guidelines

### Code Style

- Follow Java naming conventions
- Use meaningful variable and method names
- Add Javadoc comments for public APIs
- Keep methods focused and small
- Use dependency injection

### Architecture Principles

- Maintain separation of concerns (Controller → Service → Repository)
- Keep services independent and loosely coupled
- Use DTOs for API communication
- Implement proper error handling
- Write unit tests for business logic
- Write integration tests for API endpoints

### Commit Messages

Follow conventional commit format:
```
<type>(<scope>): <subject>

<body>

<footer>
```

Types: `feat`, `fix`, `docs`, `style`, `refactor`, `test`, `chore`

Example:
```
feat(gateway): add idempotency check for duplicate transactions

Implement Redis-based idempotency check with 24-hour TTL to prevent
duplicate transaction processing.

Closes #123
```

### Branch Naming

- `feature/feature-name` - New features
- `fix/bug-description` - Bug fixes
- `hotfix/critical-fix` - Critical production fixes
- `docs/documentation-update` - Documentation updates
- `refactor/refactor-description` - Code refactoring

## Pull Request Process

1. Create a new branch from `main`
2. Make your changes
3. Write/update tests
4. Ensure all tests pass: `mvn clean verify`
5. Update documentation if needed
6. Commit your changes with clear messages
7. Push to your fork
8. Create a pull request with:
   - Clear title and description
   - Reference related issues
   - Screenshots for UI changes
   - Testing instructions

### PR Checklist

- [ ] Code follows project style guidelines
- [ ] Self-reviewed the code
- [ ] Commented complex logic
- [ ] Updated documentation
- [ ] Added/updated tests
- [ ] All tests pass locally
- [ ] No merge conflicts
- [ ] Commit messages are clear

## Testing

### Running Tests

```bash
# Unit tests
mvn test

# Integration tests
mvn verify -Pintegration-test

# With coverage
mvn jacoco:report
```

### Writing Tests

- Write unit tests for business logic
- Use Testcontainers for integration tests
- Mock external dependencies where appropriate
- Aim for high code coverage (>80%)

## Reporting Issues

When reporting issues, please include:

- Clear description of the problem
- Steps to reproduce
- Expected behavior
- Actual behavior
- Environment details (OS, Java version, etc.)
- Relevant logs or error messages
- Screenshots if applicable

## Questions

For questions, please:
- Check existing documentation
- Search existing issues
- Create a new issue with the `question` label

## License

By contributing, you agree that your contributions will be licensed under the MIT License.
