import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import {
  createPasskeyCredential,
  CreationOptionsJson,
  getPasskeyAssertion,
  RequestOptionsJson,
} from 'tg.component/security/passkeys/webauthn';

const CHALLENGE = { url: '-_8', bytes: [251, 255] };
const USER_ID = { url: '__79_A', bytes: [255, 254, 253, 252] };
const CREDENTIAL_ID = { url: 'AQID', bytes: [1, 2, 3] };

const creationOptions: CreationOptionsJson = {
  challenge: CHALLENGE.url,
  rp: { id: 'tolgee.test', name: 'Tolgee' },
  user: { id: USER_ID.url, name: 'jan@tolgee.test', displayName: 'Jan' },
  pubKeyCredParams: [{ type: 'public-key', alg: -7 }],
  timeout: 300000,
  excludeCredentials: [
    { type: 'public-key', id: CREDENTIAL_ID.url, transports: ['internal'] },
  ],
  authenticatorSelection: {
    residentKey: 'required',
    requireResidentKey: true,
    userVerification: 'required',
  },
  attestation: 'none',
} as CreationOptionsJson;

const requestOptions: RequestOptionsJson = {
  challenge: CHALLENGE.url,
  rpId: 'tolgee.test',
  timeout: 300000,
  userVerification: 'required',
  allowCredentials: [{ type: 'public-key', id: CREDENTIAL_ID.url }],
} as RequestOptionsJson;

const create = vi.fn();
const get = vi.fn();

function buffer(bytes: number[]) {
  return new Uint8Array(bytes).buffer;
}

function bytesOf(value: BufferSource) {
  return Array.from(
    value instanceof ArrayBuffer
      ? new Uint8Array(value)
      : new Uint8Array(value.buffer, value.byteOffset, value.byteLength)
  );
}

function stubPublicKeyCredential(statics: Record<string, unknown> = {}) {
  vi.stubGlobal(
    'PublicKeyCredential',
    Object.assign(function () {}, statics)
  );
}

beforeEach(() => {
  create.mockReset();
  get.mockReset();
  Object.defineProperty(navigator, 'credentials', {
    value: { create, get },
    configurable: true,
  });
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('webauthn without the JSON helpers', () => {
  beforeEach(() => stubPublicKeyCredential());

  it('decodes the creation options into buffers', async () => {
    create.mockResolvedValue(registrationCredential());

    await createPasskeyCredential(creationOptions);

    const { publicKey } = create.mock.calls[0][0];
    expect(bytesOf(publicKey.challenge)).toEqual(CHALLENGE.bytes);
    expect(bytesOf(publicKey.user.id)).toEqual(USER_ID.bytes);
    expect(publicKey.user.name).toEqual('jan@tolgee.test');
    expect(publicKey.rp).toEqual({ id: 'tolgee.test', name: 'Tolgee' });
    expect(publicKey.excludeCredentials).toHaveLength(1);
    expect(bytesOf(publicKey.excludeCredentials[0].id)).toEqual(
      CREDENTIAL_ID.bytes
    );
    expect(publicKey.excludeCredentials[0].transports).toEqual(['internal']);
    expect(publicKey.authenticatorSelection).toEqual({
      residentKey: 'required',
      requireResidentKey: true,
      userVerification: 'required',
    });
  });

  it('serialises the created credential', async () => {
    create.mockResolvedValue(registrationCredential());

    const credential = await createPasskeyCredential(creationOptions);

    expect(credential).toEqual({
      id: CREDENTIAL_ID.url,
      rawId: CREDENTIAL_ID.url,
      type: 'public-key',
      response: {
        clientDataJSON: CHALLENGE.url,
        attestationObject: USER_ID.url,
        transports: ['internal', 'hybrid'],
      },
    });
  });

  it('decodes the request options into buffers', async () => {
    get.mockResolvedValue(assertionCredential(buffer(USER_ID.bytes)));
    const controller = new AbortController();

    await getPasskeyAssertion(requestOptions, controller.signal, 'conditional');

    const request = get.mock.calls[0][0];
    expect(request.signal).toBe(controller.signal);
    expect(request.mediation).toEqual('conditional');
    expect(bytesOf(request.publicKey.challenge)).toEqual(CHALLENGE.bytes);
    expect(request.publicKey.rpId).toEqual('tolgee.test');
    expect(request.publicKey.userVerification).toEqual('required');
    expect(request.publicKey.allowCredentials).toHaveLength(1);
    expect(bytesOf(request.publicKey.allowCredentials[0].id)).toEqual(
      CREDENTIAL_ID.bytes
    );
  });

  it('serialises the assertion with the user handle', async () => {
    get.mockResolvedValue(assertionCredential(buffer(USER_ID.bytes)));

    const credential = await getPasskeyAssertion(requestOptions);

    expect(credential).toEqual({
      id: CREDENTIAL_ID.url,
      rawId: CREDENTIAL_ID.url,
      type: 'public-key',
      response: {
        clientDataJSON: CHALLENGE.url,
        authenticatorData: USER_ID.url,
        signature: CREDENTIAL_ID.url,
        userHandle: USER_ID.url,
      },
    });
  });

  it('leaves out a missing user handle', async () => {
    get.mockResolvedValue(assertionCredential(null));

    const credential = await getPasskeyAssertion(requestOptions);

    expect(credential.response.userHandle).toBeUndefined();
  });

  it('turns a missing credential into NotAllowedError', async () => {
    get.mockResolvedValue(null);

    await expect(getPasskeyAssertion(requestOptions)).rejects.toMatchObject({
      name: 'NotAllowedError',
    });
  });
});

describe('webauthn with the JSON helpers', () => {
  it('prefers the browser parsers and toJSON', async () => {
    const parsedCreation = { parsed: 'creation' };
    const parsedRequest = { parsed: 'request' };
    const parseCreationOptionsFromJSON = vi.fn(() => parsedCreation);
    const parseRequestOptionsFromJSON = vi.fn(() => parsedRequest);
    stubPublicKeyCredential({
      parseCreationOptionsFromJSON,
      parseRequestOptionsFromJSON,
    });
    const registrationJson = { id: 'registration' };
    const assertionJson = { id: 'assertion' };
    create.mockResolvedValue({ toJSON: () => registrationJson });
    get.mockResolvedValue({ toJSON: () => assertionJson });

    expect(await createPasskeyCredential(creationOptions)).toBe(
      registrationJson
    );
    expect(await getPasskeyAssertion(requestOptions)).toBe(assertionJson);

    expect(parseCreationOptionsFromJSON).toHaveBeenCalledWith(creationOptions);
    expect(parseRequestOptionsFromJSON).toHaveBeenCalledWith(requestOptions);
    expect(create.mock.calls[0][0].publicKey).toBe(parsedCreation);
    expect(get.mock.calls[0][0].publicKey).toBe(parsedRequest);
  });
});

function registrationCredential() {
  return {
    id: CREDENTIAL_ID.url,
    rawId: buffer(CREDENTIAL_ID.bytes),
    type: 'public-key',
    response: {
      clientDataJSON: buffer(CHALLENGE.bytes),
      attestationObject: buffer(USER_ID.bytes),
      getTransports: () => ['internal', 'hybrid'],
    },
  };
}

function assertionCredential(userHandle: ArrayBuffer | null) {
  return {
    id: CREDENTIAL_ID.url,
    rawId: buffer(CREDENTIAL_ID.bytes),
    type: 'public-key',
    response: {
      clientDataJSON: buffer(CHALLENGE.bytes),
      authenticatorData: buffer(USER_ID.bytes),
      signature: buffer(CREDENTIAL_ID.bytes),
      userHandle,
    },
  };
}
