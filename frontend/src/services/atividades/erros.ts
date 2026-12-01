import type { ErrosAtividade } from './tipos'

export class ErroValidacao extends Error {
	readonly campos: ErrosAtividade

	constructor(message: string, campos: ErrosAtividade = {}) {
		super(message)
		this.name = 'ErroValidacao'
		this.campos = campos
	}
}

export class ErroPermissao extends Error {
	constructor(message: string) {
		super(message)
		this.name = 'ErroPermissao'
	}
}

export class ErroConflito extends Error {
	constructor(message: string) {
		super(message)
		this.name = 'ErroConflito'
	}
}

export function ehErroValidacao(error: unknown): error is ErroValidacao {
	return error instanceof ErroValidacao
}

export function ehErroPermissao(error: unknown): error is ErroPermissao {
	return error instanceof ErroPermissao
}

export function ehErroConflito(error: unknown): error is ErroConflito {
	return error instanceof ErroConflito
}
