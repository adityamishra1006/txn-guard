import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';
import './app/core/ag-grid-setup'

bootstrapApplication(App, appConfig)
  .catch((err) => console.error(err));
