import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';

import { AuthService } from '../services/auth.service';

/** TPO or COMPANY accounts (may publish job opportunity posts). The backend enforces this too. */
export const publisherGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.canPublish()) {
    return true;
  }
  return router.createUrlTree([auth.isLoggedIn() ? '/opportunities' : '/login']);
};
