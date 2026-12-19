# HAI704I Lab 5: microservices

Build everything from this folder:

    mvn clean package

Start four processes in four terminals, always from this folder:

    java -jar employee/target/employe-rest.jar          (port 8080, Lab 3)
    java -jar payroll/target/payroll.jar                (port 8081)
    java -jar equipment/target/equipment.jar            (port 8082)
    java -jar onboarding/target/onboarding.jar          (port 8083)

Send a request:

    curl -i -X POST http://localhost:8083/api/v1/onboardings -H "Content-Type: application/json" -d @requests/employee.json

On Windows PowerShell, write curl.exe instead of curl and quote the file:

    curl.exe -i -X POST http://localhost:8083/api/v1/onboardings -H "Content-Type: application/json" -d "@requests/employee.json"

Reset: restart payroll and equipment. Stop employee and delete the donnees folder.

The employee module is the code of Lab 3, unchanged. Its identifiers are in French (matricule = employee id).
