import { components } from 'tg.service/apiSchema.generated';

export type CreationOptionsJson =
  components['schemas']['PasskeyRegistrationOptionsModel']['options'];
export type RequestOptionsJson =
  components['schemas']['PasskeyAuthenticationOptionsModel']['options'];
type PasskeyRegistrationCredential =
  components['schemas']['PasskeyRegistrationCredentialDto'];
export type PasskeyAssertionCredential =
  components['schemas']['PasskeyAssertionCredentialDto'];

type PublicKeyCredentialWithJsonSupport = typeof PublicKeyCredential & {
  parseCreationOptionsFromJSON?: (
    options: CreationOptionsJson
  ) => PublicKeyCredentialCreationOptions;
  parseRequestOptionsFromJSON?: (
    options: RequestOptionsJson
  ) => PublicKeyCredentialRequestOptions;
};

type CredentialWithJson = PublicKeyCredential & {
  toJSON?: () => unknown;
};

export function isWebAuthnSupported() {
  return (
    typeof window !== 'undefined' &&
    Boolean(window.PublicKeyCredential) &&
    Boolean(navigator.credentials?.create)
  );
}

export async function isConditionalMediationAvailable() {
  if (!isWebAuthnSupported()) {
    return false;
  }
  const check = (
    PublicKeyCredential as {
      isConditionalMediationAvailable?: () => Promise<boolean>;
    }
  ).isConditionalMediationAvailable;
  if (!check) {
    return false;
  }
  try {
    return await check.call(PublicKeyCredential);
  } catch (e) {
    return false;
  }
}

export function isPasskeyNotAllowedError(e: unknown) {
  return e instanceof DOMException && e.name === 'NotAllowedError';
}

export function isPasskeyCancelledError(e: unknown) {
  return (
    isPasskeyNotAllowedError(e) ||
    (e instanceof DOMException && e.name === 'AbortError')
  );
}

export function isPasskeyAlreadyOnDeviceError(e: unknown) {
  return e instanceof DOMException && e.name === 'InvalidStateError';
}

export async function createPasskeyCredential(
  options: CreationOptionsJson,
  signal?: AbortSignal
): Promise<PasskeyRegistrationCredential> {
  const credential = (await navigator.credentials.create({
    publicKey: parseCreationOptions(options),
    signal,
  })) as CredentialWithJson | null;
  if (!credential) {
    throw new DOMException('No credential created', 'NotAllowedError');
  }
  if (typeof credential.toJSON === 'function') {
    return credential.toJSON() as PasskeyRegistrationCredential;
  }
  const response = credential.response as AuthenticatorAttestationResponse;
  return {
    id: credential.id,
    rawId: bufferToBase64Url(credential.rawId),
    type: credential.type,
    response: {
      clientDataJSON: bufferToBase64Url(response.clientDataJSON),
      attestationObject: bufferToBase64Url(response.attestationObject),
      transports: response.getTransports?.(),
    },
  };
}

export async function getPasskeyAssertion(
  options: RequestOptionsJson,
  signal?: AbortSignal,
  mediation?: CredentialMediationRequirement
): Promise<PasskeyAssertionCredential> {
  const credential = (await navigator.credentials.get({
    publicKey: parseRequestOptions(options),
    signal,
    mediation,
  })) as CredentialWithJson | null;
  if (!credential) {
    throw new DOMException('No credential returned', 'NotAllowedError');
  }
  if (typeof credential.toJSON === 'function') {
    return credential.toJSON() as PasskeyAssertionCredential;
  }
  const response = credential.response as AuthenticatorAssertionResponse;
  return {
    id: credential.id,
    rawId: bufferToBase64Url(credential.rawId),
    type: credential.type,
    response: {
      clientDataJSON: bufferToBase64Url(response.clientDataJSON),
      authenticatorData: bufferToBase64Url(response.authenticatorData),
      signature: bufferToBase64Url(response.signature),
      userHandle: response.userHandle
        ? bufferToBase64Url(response.userHandle)
        : undefined,
    },
  };
}

export function signalUnknownPasskey(rpId: string, credentialId: string) {
  const signal = (
    PublicKeyCredential as {
      signalUnknownCredential?: (options: {
        rpId: string;
        credentialId: string;
      }) => Promise<void>;
    }
  ).signalUnknownCredential;
  signal?.call(PublicKeyCredential, { rpId, credentialId }).catch(() => {});
}

function parseCreationOptions(
  options: CreationOptionsJson
): PublicKeyCredentialCreationOptions {
  const native = PublicKeyCredential as PublicKeyCredentialWithJsonSupport;
  if (native.parseCreationOptionsFromJSON) {
    return native.parseCreationOptionsFromJSON(options);
  }
  return {
    challenge: base64UrlToBuffer(options.challenge),
    rp: options.rp,
    user: { ...options.user, id: base64UrlToBuffer(options.user.id) },
    pubKeyCredParams: options.pubKeyCredParams.map((p) => ({
      type: p.type as PublicKeyCredentialType,
      alg: p.alg,
    })),
    timeout: options.timeout,
    excludeCredentials: toDescriptors(options.excludeCredentials),
    authenticatorSelection: {
      residentKey: options.authenticatorSelection
        .residentKey as ResidentKeyRequirement,
      requireResidentKey: options.authenticatorSelection.requireResidentKey,
      userVerification: options.authenticatorSelection
        .userVerification as UserVerificationRequirement,
    },
    attestation: options.attestation as AttestationConveyancePreference,
  };
}

function parseRequestOptions(
  options: RequestOptionsJson
): PublicKeyCredentialRequestOptions {
  const native = PublicKeyCredential as PublicKeyCredentialWithJsonSupport;
  if (native.parseRequestOptionsFromJSON) {
    return native.parseRequestOptionsFromJSON(options);
  }
  return {
    challenge: base64UrlToBuffer(options.challenge),
    rpId: options.rpId,
    timeout: options.timeout,
    allowCredentials: toDescriptors(options.allowCredentials),
    userVerification: options.userVerification as UserVerificationRequirement,
  };
}

function toDescriptors(
  descriptors: CreationOptionsJson['excludeCredentials'] | undefined
): PublicKeyCredentialDescriptor[] {
  return (descriptors ?? []).map((d) => ({
    type: d.type as PublicKeyCredentialType,
    id: base64UrlToBuffer(d.id),
    transports: d.transports as AuthenticatorTransport[],
  }));
}

function base64UrlToBuffer(value: string): ArrayBuffer {
  const base64 = value.replace(/-/g, '+').replace(/_/g, '/');
  const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

function bufferToBase64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = '';
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i]);
  }
  return btoa(binary)
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
}
