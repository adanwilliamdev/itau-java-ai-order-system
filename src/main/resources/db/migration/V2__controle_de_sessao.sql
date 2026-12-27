alter table usuario add column ativo boolean default true not null;
alter table usuario add column versao_token integer default 0 not null;
