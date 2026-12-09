# Quickstart (planned, not yet verified)
Prerequisites: JDK 21, Maven, graphical desktop.
After implementation: `mvn javafx:run`. After tests: `mvn clean test`.
Manual verification: convert 100 EUR to MDL and reverse; compare with displayed rate; try invalid input; select identical currencies; refresh; disconnect network and refresh; accept cache; close and reopen offline; test absent cache by temporarily renaming cache file while app is closed; restore it afterwards. Never delete user data silently.
