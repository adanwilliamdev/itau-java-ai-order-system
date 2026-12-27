-- Os valores antigos são interpretados no fuso da sessão (o mesmo da aplicação que os gravou)
alter table pedido alter column data_criacao set data type timestamp(6) with time zone;
alter table pedido alter column data_atualizacao set data type timestamp(6) with time zone;
alter table evento alter column quando set data type timestamp(6) with time zone;
alter table auditoria alter column quando set data type timestamp(6) with time zone;
