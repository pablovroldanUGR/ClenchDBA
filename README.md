# ClenchDBA
Equipo de clenches para asignatura DBA

## Ejecutar P3 en la terminal

Con Java 21 y las variables `DBA_LAB_URL` y `DBA_TOKEN` configuradas, ejecuta
`./ejecutar_servidor.sh` y, en otra terminal, `./ejecutar_bot.sh`.
La consola pide el challenge y muestra el progreso del bot, su siguiente objetivo,
el tipo de objetivo y la energía restante, sin ventanas.
Más detalles en [P3/comunicacion/README.md](P3/comunicacion/README.md).

## Cosas Importantes para las ejecuciones
- En Ubuntu, para crear variables de entorno del sistema, se asignan en el archivo /etc/environment. Para utilizarlas desde una terminal concreta, se usa el comando set /etc/environment. 

## Diagrama UML

La documentación UML está en [docs/uml](docs/uml/README.md).

- [Diagrama general de relaciones](docs/uml/general/DIAGRAMA_GENERAL.drawio).
- [Diagramas individuales por clase](docs/uml/README.md#diagramas-individuales).
- [Diagrama completo en draw.io](docs/uml/completo/DIAGRAMA_CLASES.drawio).
- [Abrir SVG ampliable](docs/uml/completo/DIAGRAMA_CLASES.svg).
- [Abrir PDF](docs/uml/completo/DIAGRAMA_CLASES.pdf).
