# HAI704I · TP5 : Microservices

**Binôme :** Ethan Baudrand, Neha Hajee

Intégration d'un nouvel employé à travers quatre services Spring Boot :

```
                          +--> employee   :8080   code du TP3, inchangé
curl --> onboarding :8083 +--> payroll    :8081   fourni
         (orchestrateur)  +--> equipment  :8082   fourni
```

L'orchestrateur `onboarding` crée l'employé, ouvre son compte de paie, puis lui attribue un portable.
En cas d'échec, il compense les étapes déjà faites (Saga) et résiste aux pannes (timeouts, retry, `EQUIPMENT_PENDING`).

## Prérequis

- **Java 17** ou plus récent (`java -version`)
- **Maven 3.9** ou plus récent (`mvn -version`)
- `curl` (ou Postman)
- Ports libres : 8080, 8081, 8082, 8083

## Compiler

Toutes les commandes se lancent **depuis le dossier du code** (`source/` dans l'archive, `lab5-starter/` dans le dépôt git) :

```sh
cd source
mvn clean package
```

On obtient quatre jars : `employee/target/employe-rest.jar`, `payroll/target/payroll.jar`,
`equipment/target/equipment.jar`, `onboarding/target/onboarding.jar`.

## Démarrer les quatre services

Un terminal par service, toujours depuis `source/` :

```sh
java -jar employee/target/employe-rest.jar      # port 8080
java -jar payroll/target/payroll.jar            # port 8081
java -jar equipment/target/equipment.jar        # port 8082
java -jar onboarding/target/onboarding.jar      # port 8083
```

Vérifier que les trois services métier répondent :

```sh
curl -i http://localhost:8080/api/v1/employes
curl -i http://localhost:8081/api/v1/payroll-accounts
curl -i http://localhost:8082/api/v1/assignments
```

Options de lancement utiles pour les tests :

| Service   | Option                       | Effet                                                  |
|-----------|------------------------------|--------------------------------------------------------|
| payroll   | `--payroll.fail-first=N`     | les N premiers `POST` répondent 503                    |
| equipment | `--equipment.stock=N`        | nombre de portables disponibles (2 par défaut)         |
| equipment | `--equipment.delay-ms=N`     | equipment attend N ms avant de répondre                |

## Réinitialiser les données

payroll et equipment gardent leurs données en mémoire. employee les écrit dans `donnees/` (base H2 sur disque).

1. Arrêter (Ctrl+C) et relancer payroll et equipment.
2. Arrêter employee, supprimer le dossier de données, puis relancer employee :
   ```sh
   rm -rf donnees                          # Windows PowerShell : Remove-Item -Recurse -Force donnees
   java -jar employee/target/employe-rest.jar
   ```

**Il faut réinitialiser avant chaque test ci-dessous.**

## Requête d'intégration

```sh
curl -i -X POST http://localhost:8083/api/v1/onboardings \
     -H "Content-Type: application/json" -d @requests/employee.json
```

Windows PowerShell : écrire `curl.exe` au lieu de `curl` et mettre le fichier entre guillemets : `-d "@requests/employee.json"`.

Après chaque requête, voir ce qu'il reste :

```sh
curl -i http://localhost:8080/api/v1/employes/E-2001
curl -i http://localhost:8081/api/v1/payroll-accounts
```

## Tests et résultats attendus

| Étape | Test                     | Lancement particulier                                        | Code attendu | État après la requête                                |
|-------|--------------------------|--------------------------------------------------------------|--------------|------------------------------------------------------|
| 1     | Cas nominal              | aucun                                                        | **201**      | `COMPLETED`, `laptopId` = `LAPTOP-1`, employé et compte présents |
| 2     | Plus de stock            | `java -jar equipment/target/equipment.jar --equipment.stock=0` | **409**      | employé en 404, payroll `[]` (compensé)               |
| 3     | Panne passagère payroll  | `java -jar payroll/target/payroll.jar --payroll.fail-first=2`  | **201**      | `COMPLETED` après 2 nouvelles tentatives (≈ 1,5 s)    |
| 3     | Panne longue payroll     | `java -jar payroll/target/payroll.jar --payroll.fail-first=99` | **503**      | employé en 404, payroll `[]` (compensé)               |
| 3     | Equipment arrêté         | ne pas lancer equipment (ou l'arrêter)                       | **202**      | `EQUIPMENT_PENDING`, employé et compte présents       |
| 3     | Equipment lent           | `java -jar equipment/target/equipment.jar --equipment.delay-ms=6000` | **202** en moins de 5 s | `EQUIPMENT_PENDING`, employé et compte présents |

Pour mesurer le temps du dernier test : `time curl -s -o /dev/null -w "%{http_code}\n" -X POST ...` (≈ 2 s, à cause du timeout de lecture).

## Ce qui est fait

- **Étape 1** : `PayrollClient.open`, `PayrollClient.close` et `EquipmentClient.assign`, tous appelés via `Remote.call`.
- **Étape 2** : Saga orchestrée dans `OnboardingService`. Si payroll échoue (503 en cas de panne, 409 en cas de refus) ou si equipment refuse (409), on ferme le compte puis on supprime l'employé, dans l'ordre inverse. Une compensation qui échoue est journalisée et n'empêche pas la suivante.
- **Étape 3A** : timeout de connexion et de lecture de 2 s (`remote.timeout-ms`) sur tous les clients, dans `ClientFactory`.
- **Étape 3B** : `Retry` fait au plus 3 tentatives, avec une attente de 500 ms puis 1000 ms. On réessaie seulement si le service est injoignable ou répond 5xx. `Retry` est appliqué à `payroll.open`.
- **Étape 3C** : si equipment est injoignable, trop lent ou répond 5xx, on garde ce qui est fait et on renvoie `EQUIPMENT_PENDING` (202).

Les six tests ci-dessus donnent le résultat attendu.

## Limites

- Un onboarding en `EQUIPMENT_PENDING` n'est pas repris automatiquement : il n'y a ni file d'attente ni tâche planifiée. Il faut renvoyer l'attribution à la main (`POST /api/v1/assignments`, idempotent par `employeeId`).
- Le retry ne s'applique qu'à `payroll.open`, comme demandé. Les appels à employee et les compensations ne sont pas réessayés : si une compensation échoue, elle est seulement journalisée (`compensation FAILED`).
- L'état d'un onboarding n'est pas stocké. Si l'orchestrateur s'arrête au milieu d'une Saga, les étapes déjà faites ne sont pas compensées.
