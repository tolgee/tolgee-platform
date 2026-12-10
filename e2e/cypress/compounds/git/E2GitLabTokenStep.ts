import { gcy, gcyAdvanced } from '../../common/shared';
import { waitForGlobalLoading } from '../../common/loading';
import { E2GitConnectDialog } from './E2GitConnectDialog';

export class E2GitLabTokenStep {
  typeToken(token: string) {
    gcy('git-gitlab-token').find('input').clear().type(token);
    return this;
  }

  chooseSelfManaged() {
    gcyAdvanced({
      value: 'git-gitlab-instance',
      instance: 'self-managed',
    }).click();
    return this;
  }

  shouldNotAskForUrl() {
    gcy('git-gitlab-url').should('not.exist');
    return this;
  }

  typeUrl(url: string) {
    gcy('git-gitlab-url').find('input').clear().type(url);
    return this;
  }

  /** Sends the token and stays on the step, for a token or an address that is refused. */
  submitRefused() {
    gcy('git-gitlab-token-submit').click();
    waitForGlobalLoading();
    return this;
  }

  /** Sends a token GitLab accepts. The Connect form follows. */
  submit(): E2GitConnectDialog {
    gcy('git-gitlab-token-submit').click();
    waitForGlobalLoading();
    gcy('git-gitlab-token').should('not.exist');
    return new E2GitConnectDialog();
  }

  shouldRejectToken() {
    gcy('git-gitlab-token').find('.Mui-error').should('exist');
    return this;
  }

  shouldRefuseUrl() {
    gcy('git-gitlab-url').find('.Mui-error').should('exist');
    return this;
  }

  /** Replacing a kept token keeps its GitLab, so the instance is not asked for. */
  shouldOnlyAskForToken() {
    gcy('git-gitlab-token').should('be.visible');
    gcy('git-gitlab-instance').should('not.exist');
    return this;
  }

  shouldNotOfferBack() {
    gcy('git-gitlab-token-back').should('not.exist');
    return this;
  }

  /** Over the Connect or Edit form this closes only the token step. */
  cancel() {
    gcy('git-gitlab-token-cancel').click();
    gcy('git-gitlab-token').should('not.exist');
  }
}
