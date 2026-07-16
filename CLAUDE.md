# Project Instructions

## Architecture

Convert the monolithic application into:

1. auth-service
2. training-service
3. assessment-service
4. placement-service
5. ojt-stipend-service
6. platform-service

Infrastructure:

- Config Server
- Eureka Server
- API Gateway
- Spring Security
- JWT
- OpenFeign
- Resilience4j

## Technology Stack

- Java 21
- Spring Boot 3
- Maven
- MySQL

## Layer Structure

- entity
- dto
- mapper
- repository
- service
- controller
- exception
- config
- common
- aspect

## Repository Rule

Use PagingAndSortingRepository whenever sufficient.
Use JpaRepository only when necessary.

## Testing

- JUnit 5
- Mockito

## Logging

- Spring AOP
- Log service methods
- Log controller methods
- Store logs in spring.log

## Working Rules

- Never regenerate existing files.
- Modify existing files whenever possible.
- Create only missing files.
- Minimize output.
- Follow project structure.
- Reuse code from monolith whenever possible.
- Avoid duplicate implementations.