-- El RUN deja de ser obligatorio para clientes.
-- Se conserva el índice único: MySQL permite múltiples valores NULL.
ALTER TABLE usuario MODIFY COLUMN run VARCHAR(9) NULL;
