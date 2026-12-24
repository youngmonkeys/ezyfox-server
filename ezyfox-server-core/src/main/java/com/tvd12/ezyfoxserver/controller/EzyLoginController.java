package com.tvd12.ezyfoxserver.controller;

import com.tvd12.ezyfoxserver.constant.EzyEventType;
import com.tvd12.ezyfoxserver.constant.EzyILoginError;
import com.tvd12.ezyfoxserver.constant.EzyLoginError;
import com.tvd12.ezyfoxserver.context.EzyServerContext;
import com.tvd12.ezyfoxserver.context.EzyZoneContext;
import com.tvd12.ezyfoxserver.entity.EzySession;
import com.tvd12.ezyfoxserver.event.EzySimpleUserLoginEvent;
import com.tvd12.ezyfoxserver.event.EzyUserLoginEvent;
import com.tvd12.ezyfoxserver.exception.EzyLoginErrorException;
import com.tvd12.ezyfoxserver.exception.EzyMaxUserException;
import com.tvd12.ezyfoxserver.exception.EzyZoneNotFoundException;
import com.tvd12.ezyfoxserver.request.EzyLoginParams;
import com.tvd12.ezyfoxserver.request.EzyLoginRequest;
import com.tvd12.ezyfoxserver.response.EzyErrorParams;
import com.tvd12.ezyfoxserver.response.EzyLoginErrorResponse;
import com.tvd12.ezyfoxserver.response.EzyResponse;

import static com.tvd12.ezyfoxserver.exception.EzyLoginErrorException.*;

public class EzyLoginController
    extends EzyAbstractServerController
    implements EzyServerController<EzyLoginRequest> {

    @Override
    public void handle(EzyServerContext ctx, EzyLoginRequest request) {
        try {
            EzySession session = request.getSession();
            if (session.isLoggedIn()) {
                throw new EzyLoginErrorException(EzyLoginError.ALREADY_LOGIN);
            }
            EzyLoginParams params = request.getParams();
            EzyZoneContext zoneContext = ctx.getZoneContext(params.getZoneName());
            EzyUserLoginEvent loginEvent = newLoginEvent(session, params);
            try {
                control(ctx, zoneContext, loginEvent);
            } finally {
                loginEvent.release();
            }
        } catch (EzyLoginErrorException e) {
            processException(ctx, request.getSession(), e);
            throw e;
        } catch (EzyMaxUserException e) {
            processException(ctx, request.getSession(), maximumUsers(e));
            throw e;
        } catch (EzyZoneNotFoundException e) {
            processException(ctx, request.getSession(), zoneNotFound(e));
            throw e;
        } catch (Exception e) {
            processException(ctx, request.getSession(), serverError(e));
            throw e;
        }
    }

    protected void processException(
        EzyServerContext ctx,
        EzySession session,
        EzyLoginErrorException e
    ) {
        responseLoginError(ctx, session, e.getError());
    }

    protected void control(
        EzyServerContext ctx,
        EzyZoneContext zoneContext,
        EzyUserLoginEvent event
    ) {
        firePluginEvent(zoneContext, event);
        process(ctx, zoneContext, event);
    }

    protected void process(
        EzyServerContext ctx,
        EzyZoneContext zoneContext,
        EzyUserLoginEvent event
    ) {
        EzyLoginProcessor processor = new EzyLoginProcessor(ctx);
        processor.apply(zoneContext, event);
    }

    protected void firePluginEvent(
        EzyZoneContext ctx,
        EzyUserLoginEvent event
    ) {
        ctx.broadcastPlugins(EzyEventType.USER_LOGIN, event, false);
    }

    protected EzyUserLoginEvent newLoginEvent(
        EzySession session,
        EzyLoginParams params
    ) {
        return new EzySimpleUserLoginEvent(
            session,
            params.getZoneName(),
            params.getUsername(),
            params.getPassword(), params.getData());
    }

    protected void responseLoginError(
        EzyServerContext ctx,
        EzySession session,
        EzyILoginError error
    ) {
        EzyResponse response = newLoginErrorResponse(error);
        ctx.send(response, session, false);
    }

    protected EzyResponse newLoginErrorResponse(EzyILoginError error) {
        EzyErrorParams params = new EzyErrorParams();
        params.setError(error);
        return new EzyLoginErrorResponse(params);
    }
}
