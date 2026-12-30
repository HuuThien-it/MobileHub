# Architecture

```mermaid
flowchart TD
 A[Browser / Thymeleaf] --> B[Spring MVC controllers]
 B --> C[Feature services]
 C --> D[Salespoint / JPA]
 D --> E[(H2 or MySQL)]
```

Feature-oriented packages cover account, catalog, inventory, sales and order history. Server-side authorization remains mandatory. Checkout uses transactions and a database mutex; Salespoint order completion updates inventory. Historical order prices are snapshots. See README and docs/uml for details. This overview does not replace the UML submission.
